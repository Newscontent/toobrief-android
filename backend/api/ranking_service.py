"""Server-side feed ranking."""

import time

from models import ArticleRow

SENSITIVE_DOWNRANK = {
    "GovernmentPolicies",
    "Crime",
    "War",
    "Religion",
}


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


def compute_rank_score(
    article: ArticleRow,
    *,
    user_interest: float = 0.0,
    trending: float = 0.0,
    location_match: float = 0.0,
    source_trust: float = 0.7,
    now_ms: int | None = None,
) -> float:
    now = now_ms or int(time.time() * 1000)
    freshness = _freshness_score(article.published_at_epoch_millis, now)
    trust = max(0.0, min(1.0, source_trust))
    trend = max(0.0, min(1.0, trending))
    location = max(0.0, min(1.0, location_match))
    interest = max(0.0, min(1.0, user_interest))
    boost = max(0.0, min(1.0, (article.editor_boost or 0.0) / 10.0))

    score = (
        0.30 * freshness
        + 0.20 * trust
        + 0.20 * trend
        + 0.15 * location
        + 0.10 * interest
        + 0.05 * boost
    )
    if article.category in SENSITIVE_DOWNRANK:
        score *= 0.9
    if article.ai_confidence is not None and article.ai_confidence < 0.6:
        score *= 0.85
    return round(score, 4)


def sort_articles_for_feed(
    rows: list[ArticleRow],
    *,
    user_interest_by_category: dict[str, float] | None = None,
    trending_by_cluster: dict[str, float] | None = None,
    source_trust_by_id: dict[str, float] | None = None,
    user_region: str = "",
) -> list[ArticleRow]:
    interests = user_interest_by_category or {}
    trending = trending_by_cluster or {}
    trust_map = source_trust_by_id or {}
    now = int(time.time() * 1000)
    scored: list[tuple[float, ArticleRow]] = []
    for row in rows:
        interest = interests.get(row.category, 0.0)
        trend = trending.get(row.cluster_id or "", 0.0)
        trust = trust_map.get(row.source_id or "", 0.7)
        location = location_match_score(row, user_region) if user_region else 0.0
        score = compute_rank_score(
            row,
            user_interest=interest,
            trending=trend,
            location_match=location,
            source_trust=trust,
            now_ms=now,
        )
        scored.append((score, row))
    scored.sort(key=lambda item: (-item[0], -item[1].published_at_epoch_millis))
    return [row for _, row in scored]


def location_match_score(article: ArticleRow, region: str) -> float:
    if not region:
        return 0.0
    if article.region == region:
        return 1.0
    if article.region == "global":
        return 0.35
    return 0.0
