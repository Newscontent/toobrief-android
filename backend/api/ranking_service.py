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

FOR_YOU_WEIGHTS = {
    "freshness": 0.35,
    "importance": 0.25,
    "trending": 0.15,
    "personalization": 0.25,
}

# Slot shares for For You multi-pool interleave.
FOR_YOU_POOL_SHARES = {
    "interest": 0.40,
    "trending": 0.30,
    "local": 0.20,
    "discovery": 0.10,
}


def _load_weights(variant: str = "") -> dict[str, float]:
    if (variant or "").strip().lower() in {"for_you", "foryou", "for-you"}:
        base = FOR_YOU_WEIGHTS
    else:
        base = DEFAULT_WEIGHTS
    raw = os.getenv("RANKING_WEIGHTS", "").strip()
    if not raw:
        return base
    try:
        parsed = json.loads(raw)
        return {**base, **parsed}
    except json.JSONDecodeError:
        return base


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
    ranking_variant: str = "",
) -> float:
    now = now_ms or int(time.time() * 1000)
    weights = _load_weights(ranking_variant)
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
    ranking_variant: str = "",
    user_city: str = "",
) -> list[ArticleRow]:
    ranked = _score_feed_rows(
        rows,
        user_interest_by_category=user_interest_by_category,
        trending_by_cluster=trending_by_cluster,
        source_trust_by_id=source_trust_by_id,
        user_region=user_region,
        topic_affinity=topic_affinity,
        ranking_variant=ranking_variant,
        user_city=user_city,
    )
    return [row for _, row, _meta in ranked]


def build_for_you_feed(
    rows: list[ArticleRow],
    *,
    user_interest_by_category: dict[str, float] | None = None,
    trending_by_cluster: dict[str, float] | None = None,
    source_trust_by_id: dict[str, float] | None = None,
    user_region: str = "",
    topic_affinity: dict[str, float] | None = None,
    user_city: str = "",
    favorite_labels: list[str] | None = None,
) -> list[tuple[ArticleRow, str, str]]:
    """Multi-pool For You mix → (article, recommendationReason, recommendationLabel)."""
    scored = _score_feed_rows(
        rows,
        user_interest_by_category=user_interest_by_category,
        trending_by_cluster=trending_by_cluster,
        source_trust_by_id=source_trust_by_id,
        user_region=user_region,
        topic_affinity=topic_affinity,
        ranking_variant="for_you",
        user_city=user_city,
    )
    interests = user_interest_by_category or {}
    topic_boost = topic_affinity or {}
    favorites = {label.strip() for label in (favorite_labels or []) if label.strip()}
    personal_cats = {
        cat
        for cat, weight in {**interests, **topic_boost}.items()
        if weight >= 0.15
    }

    personal: list[tuple[float, ArticleRow, dict]] = []
    trending_pool: list[tuple[float, ArticleRow, dict]] = []
    local_pool: list[tuple[float, ArticleRow, dict]] = []
    discovery: list[tuple[float, ArticleRow, dict]] = []

    for score, row, meta in scored:
        is_personal = row.category in personal_cats or meta.get("interest", 0) >= 0.35
        is_local = meta.get("location", 0) >= 0.5 or _city_match(row, user_city)
        is_trending = meta.get("trending", 0) >= 0.35
        if is_personal:
            personal.append((score, row, meta))
        elif is_local:
            local_pool.append((score + 0.05, row, meta))
        elif is_trending:
            trending_pool.append((score, row, meta))
        else:
            discovery.append((score, row, meta))

    # Fill empty pools from remaining scored list so feed never collapses.
    if not personal:
        personal = scored[: max(4, len(scored) // 3)]
    if not trending_pool:
        personal_ids = {r.id for _, r, _ in personal}
        trending_pool = [item for item in scored if item[1].id not in personal_ids][
            : max(3, len(scored) // 4)
        ]
    if not local_pool:
        local_pool = [
            item
            for item in scored
            if item[1].category == "DistrictNews" or _city_match(item[1], user_city)
        ][:4] or scored[-max(2, len(scored) // 8) :]
    if not discovery:
        used_ids = {r.id for _, r, _ in personal + trending_pool + local_pool}
        discovery = [item for item in scored if item[1].id not in used_ids][:8]

    for pool in (personal, trending_pool, local_pool, discovery):
        pool.sort(key=lambda item: (-item[0], -item[1].published_at_epoch_millis))

    pattern = _for_you_slot_pattern(40)
    pools = {
        "interest": personal,
        "trending": trending_pool,
        "local": local_pool,
        "discovery": discovery,
    }
    cursors = {key: 0 for key in pools}
    used: set[str] = set()
    mixed: list[tuple[ArticleRow, str, str]] = []

    def next_from(pool_key: str) -> tuple[ArticleRow, str, str] | None:
        pool = pools[pool_key]
        while cursors[pool_key] < len(pool):
            _, row, meta = pool[cursors[pool_key]]
            cursors[pool_key] += 1
            if row.id in used:
                continue
            used.add(row.id)
            label = _recommendation_label(pool_key, row, favorites, topic_boost)
            return row, pool_key, label
        return None

    for slot in pattern:
        item = next_from(slot)
        if item is not None:
            mixed.append(item)
        if len(mixed) >= len(scored):
            break

    # Append leftovers in score order.
    for score, row, meta in scored:
        if row.id in used:
            continue
        reason = "discovery"
        if row.category in personal_cats:
            reason = "interest"
        elif _city_match(row, user_city) or meta.get("location", 0) >= 0.5:
            reason = "local"
        elif meta.get("trending", 0) >= 0.35:
            reason = "trending"
        mixed.append((row, reason, _recommendation_label(reason, row, favorites, topic_boost)))
    return mixed


def _for_you_slot_pattern(length: int) -> list[str]:
    # Approximate 40/30/20/10 with repeating P-T-P-L-P-T-P-D…
    unit = [
        "interest",
        "trending",
        "interest",
        "local",
        "interest",
        "trending",
        "interest",
        "discovery",
    ]
    out: list[str] = []
    while len(out) < length:
        out.extend(unit)
    return out[:length]


def _city_match(article: ArticleRow, city: str) -> bool:
    needle = (city or "").strip().lower()
    if len(needle) < 2:
        return False
    hay = " ".join(
        [
            article.headline or "",
            getattr(article, "location", None) or "",
            getattr(article, "tags", None) or "",
            article.summary or "",
        ]
    ).lower()
    return needle in hay


def _recommendation_label(
    reason: str,
    row: ArticleRow,
    favorites: set[str],
    topic_boost: dict[str, float],
) -> str:
    if reason == "interest":
        for label in favorites:
            if label.lower() in (row.category or "").lower() or label.lower() in (
                row.headline or ""
            ).lower():
                return f"Because you follow {label}"
        # Prefer highest affinity category label
        if row.category in topic_boost:
            pretty = row.category
            for fav in favorites:
                if fav.replace(" ", "").lower() in pretty.lower().replace(" ", ""):
                    return f"Because you follow {fav}"
            return f"Because you follow {pretty}"
        return "Because it matches your interests"
    if reason == "local":
        return "Local for you"
    if reason == "trending":
        return "Trending now"
    return "Something new to explore"


def _score_feed_rows(
    rows: list[ArticleRow],
    *,
    user_interest_by_category: dict[str, float] | None = None,
    trending_by_cluster: dict[str, float] | None = None,
    source_trust_by_id: dict[str, float] | None = None,
    user_region: str = "",
    topic_affinity: dict[str, float] | None = None,
    ranking_variant: str = "",
    user_city: str = "",
) -> list[tuple[float, ArticleRow, dict]]:
    from image_resolver import is_generic_publisher_image_url

    interests = user_interest_by_category or {}
    topic_boost = topic_affinity or {}
    trending = trending_by_cluster or {}
    trust_map = source_trust_by_id or {}
    scored: list[tuple[float, ArticleRow, dict]] = []
    for row in rows:
        interest = interests.get(row.category, 0.0)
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
        if _city_match(row, user_city):
            interest = min(1.0, interest + 0.2)
        trend = trending.get(row.cluster_id or "", 0.0)
        trust = trust_map.get(row.source_id or "", 0.7)
        location = location_match_score(row, user_region) if user_region else 0.0
        if _city_match(row, user_city):
            location = max(location, 0.85)
        score = compute_rank_score(
            row,
            user_interest=interest,
            trending=trend,
            location_match=location,
            source_trust=trust,
            ranking_variant=ranking_variant,
        )
        image = (
            (getattr(row, "hosted_image_url", None) or "")
            or (row.image_url or "")
            or (getattr(row, "poster_url", None) or "")
            or (getattr(row, "thumbnail_url", None) or "")
        ).strip()
        if not image or is_generic_publisher_image_url(image):
            continue
        score *= 1.15
        scored.append(
            (
                score,
                row,
                {
                    "interest": interest,
                    "trending": trend,
                    "location": location,
                },
            )
        )
    scored.sort(key=lambda item: (-item[0], -item[1].published_at_epoch_millis))
    return scored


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
