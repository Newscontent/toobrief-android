"""Server-side feed ranking."""

import json
import os
import time

from models import ArticleRow

SENSITIVE_DOWNRANK = {
    "GovernmentPolicies",
    "Crime",
    "War",
    "Religion",
}

DEFAULT_WEIGHTS = {
    "freshness": 0.50,
    "importance": 0.25,
    "trending": 0.15,
    "personalization": 0.10,
}


def _load_weights() -> dict[str, float]:
    raw = os.getenv("RANKING_WEIGHTS", "").strip()
    if not raw:
        return DEFAULT_WEIGHTS
    try:
        parsed = json.loads(raw)
        return {**DEFAULT_WEIGHTS, **parsed}
    except json.JSONDecodeError:
        return DEFAULT_WEIGHTS


def _freshness_score(published_at_ms: int, now_ms: int) -> float:
    age_hours = max(0.0, (now_ms - published_at_ms) / 3_600_000)
    if age_hours <= 1:
        return 1.0
    if age_hours <= 6:
        return 0.85
    if age_hours <= 24:
        return 0.65
    if age_hours <= 72:
        return 0.4
    return 0.2


def compute_importance_score(
    article: ArticleRow,
    *,
    source_trust: float = 0.7,
    quality_score: float = 0.8,
    cluster_source_count: float = 0.0,
) -> float:
    trust = max(0.0, min(1.0, source_trust))
    quality = max(0.0, min(1.0, quality_score))
    cluster = max(0.0, min(1.0, cluster_source_count))
    boost = max(0.0, min(1.0, (article.editor_boost or 0.0) / 10.0))
    stored = article.importance_score
    if stored is not None:
        return max(0.0, min(1.0, stored))
    return 0.4 * trust + 0.3 * quality + 0.2 * cluster + 0.1 * boost


def compute_rank_score(
    article: ArticleRow,
    *,
    user_interest: float = 0.0,
    trending: float = 0.0,
    location_match: float = 0.0,
    source_trust: float = 0.7,
    quality_score: float = 0.8,
    cluster_source_count: float = 0.0,
    now_ms: int | None = None,
    store_components: bool = False,
) -> float:
    now = now_ms or int(time.time() * 1000)
    weights = _load_weights()
    freshness = _freshness_score(article.published_at_epoch_millis, now)
    importance = compute_importance_score(
        article,
        source_trust=source_trust,
        quality_score=quality_score,
        cluster_source_count=cluster_source_count,
    )
    trend = max(0.0, min(1.0, trending))
    personalization = max(0.0, min(1.0, user_interest))
    # Location folded into personalization when region is set
    if location_match > 0:
        personalization = min(1.0, personalization + 0.25 * location_match)

    score = (
        weights["freshness"] * freshness
        + weights["importance"] * importance
        + weights["trending"] * trend
        + weights["personalization"] * personalization
    )
    if article.category in SENSITIVE_DOWNRANK:
        score *= 0.9
    if article.ai_confidence is not None and article.ai_confidence < 0.6:
        score *= 0.85

    if store_components:
        article.rank_components = json.dumps(
            {
                "freshness": round(freshness * 100, 2),
                "importance": round(importance * 100, 2),
                "trending": round(trend * 100, 2),
                "personalization": round(personalization * 100, 2),
            }
        )
    return round(score, 4)


def sort_articles_for_feed(
    rows: list[ArticleRow],
    *,
    user_interest_by_category: dict[str, float] | None = None,
    trending_by_cluster: dict[str, float] | None = None,
    source_trust_by_id: dict[str, float] | None = None,
    user_region: str = "",
    topic_affinity: dict[str, float] | None = None,
) -> list[ArticleRow]:
    from image_resolver import is_generic_publisher_image_url

    interests = user_interest_by_category or {}
    topic_boost = topic_affinity or {}
    trending = trending_by_cluster or {}
    trust_map = source_trust_by_id or {}
    scored: list[tuple[float, ArticleRow]] = []
    for row in rows:
        interest = interests.get(row.category, 0.0)
        # Onboarding favorites mapped onto categories.
        if row.category in topic_boost:
            interest = min(1.0, interest + topic_boost[row.category] * 0.45)
        for topic, weight in topic_boost.items():
            if topic == row.category:
                continue
            if topic.lower() in (row.headline or "").lower():
                interest = min(1.0, interest + weight * 0.3)
            tags = (row.tags or "").lower()
            if topic.lower() in tags:
                interest = min(1.0, interest + weight * 0.2)
        trend = trending.get(row.cluster_id or "", 0.0)
        trust = trust_map.get(row.source_id or "", 0.7)
        location = location_match_score(row, user_region) if user_region else 0.0
        score = compute_rank_score(
            row,
            user_interest=interest,
            trending=trend,
            location_match=location,
            source_trust=trust,
        )
        # Prefer stories with a real photo; imageless rows should already be
        # filtered by feed_quality — keep a hard skip as defense in depth.
        image = (
            (getattr(row, "hosted_image_url", None) or "")
            or (row.image_url or "")
            or (getattr(row, "poster_url", None) or "")
            or (getattr(row, "thumbnail_url", None) or "")
        ).strip()
        if not image or is_generic_publisher_image_url(image):
            continue
        score *= 1.15
        scored.append((score, row))
    scored.sort(key=lambda item: (-item[0], -item[1].published_at_epoch_millis))
    return [row for _, row in scored]


def location_match_score(article: ArticleRow, region: str) -> float:
    if not region:
        # Product default: surface India stories first for undecided users.
        if article.region == "in":
            return 1.0
        if article.region == "global":
            return 0.35
        return 0.0
    normalized = region.strip().lower()
    if normalized in {"", "global", "international", "world"}:
        if article.region == "in":
            return 1.0
        if article.region == "global":
            return 0.4
        return 0.15
    if article.region == normalized:
        return 1.0
    if article.region == "global":
        return 0.35
    return 0.0
