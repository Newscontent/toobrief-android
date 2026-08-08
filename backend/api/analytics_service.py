"""Derive ranking signals from user_events, clusters, and sources."""

import json
import os
import time
from collections import Counter

from sqlalchemy.orm import Session

from models import (
    ArticleClusterRow,
    ArticleRow,
    FeedImpressionRow,
    SourceRow,
    UserEventRow,
)
from user_profile_service import favorite_topics_for_device

INTEREST_LOOKBACK_MS = 30 * 24 * 60 * 60 * 1000
TRENDING_LOOKBACK_MS = 6 * 60 * 60 * 1000
# How long a view/learned/impression keeps a story demoted in the feed.
SEEN_DEMOTE_LOOKBACK_MS = max(
    3_600_000,
    int(os.getenv("FEED_SEEN_DEMOTE_HOURS", "24")) * 3_600_000,
)
SEEN_EVENT_TYPES = ("view", "learned", "impression")


def _parse_metadata(raw: str | None) -> dict:
    if not raw:
        return {}
    try:
        value = json.loads(raw)
        return value if isinstance(value, dict) else {}
    except json.JSONDecodeError:
        return {}


def user_interest_by_device(session: Session, device_id: str) -> dict[str, float]:
    if not device_id or device_id == "anonymous":
        return {}
    cutoff = int(time.time() * 1000) - INTEREST_LOOKBACK_MS
    rows = (
        session.query(
            ArticleRow.category, UserEventRow.event_type, UserEventRow.metadata_json
        )
        .join(UserEventRow, UserEventRow.article_id == ArticleRow.id)
        .filter(UserEventRow.device_id == device_id)
        .filter(UserEventRow.recorded_at_epoch_millis >= cutoff)
        .filter(
            UserEventRow.event_type.in_(
                ["view", "bookmark", "share", "video_view", "learned", "skip", "hide", "like"]
            )
        )
        .all()
    )
    if not rows:
        return {}
    weights = {
        "view": 1.0,
        "bookmark": 2.0,
        "like": 1.75,
        "share": 2.5,
        "video_view": 1.5,
        "learned": 3.0,
        "skip": -1.5,
        "hide": -2.0,
    }
    scores: Counter[str] = Counter()
    for category, event_type, metadata_json in rows:
        weight = weights.get(event_type, 1.0)
        meta = _parse_metadata(metadata_json)
        dwell_ms = int(meta.get("durationMs") or meta.get("dwellMs") or 0)
        if event_type == "skip" or (event_type == "impression" and dwell_ms == 0):
            weight = -1.5
        elif dwell_ms >= 2000:
            weight *= min(2.0, 1.0 + dwell_ms / 10_000)
        scores[category] += weight
    # Shift negatives so max-normalization still works.
    min_score = min(scores.values()) if scores else 0.0
    if min_score < 0:
        for category in list(scores.keys()):
            scores[category] = scores[category] - min_score
    max_score = max(scores.values()) if scores else 1.0
    if max_score <= 0:
        return {}
    return {category: min(1.0, score / max_score) for category, score in scores.items()}


# Map onboarding / favorite topic labels onto article categories.
_TOPIC_TO_CATEGORIES: dict[str, list[str]] = {
    "exam": ["Education", "GovernmentPolicies", "Politics", "India"],
    "current affairs": ["Education", "GovernmentPolicies", "Politics", "India"],
    "ai": ["ArtificialIntelligence", "MachineLearning", "Technology"],
    "artificial intelligence": ["ArtificialIntelligence", "MachineLearning"],
    "ai & technology": ["ArtificialIntelligence", "Technology", "MachineLearning"],
    "technology": ["Technology", "Programming", "DeveloperTools"],
    "trending": ["ArtificialIntelligence", "Technology", "WorldNews", "Business"],
    "money & business": ["Business", "Finance"],
    "cricket & sports": ["Sports"],
    "entertainment": ["Entertainment", "Bollywood"],
    "india": ["DistrictNews", "GovernmentSchemes", "GovernmentPolicies"],
    "world": ["WorldNews"],
    "local news": ["DistrictNews"],
    "startups": ["Startups", "Business"],
    "health": ["Healthcare"],
    "learning": ["Education", "DistrictNews", "GovernmentSchemes"],
    "jobs": ["Jobs", "Hiring", "Layoffs", "RemoteWork"],
    "careers": ["Jobs", "Hiring", "Layoffs"],
    "science": ["Science", "Education"],
    "civic": ["GovernmentPolicies", "Education", "India"],
}


def topic_affinity_by_device(session: Session, device_id: str) -> dict[str, float]:
    """Favorite topics → category affinity (plus raw topic keys for headline match)."""
    topics = favorite_topics_for_device(session, device_id)
    if not topics:
        return {}
    affinity: dict[str, float] = {}
    for topic in topics:
        key = topic.strip()
        if not key:
            continue
        affinity[key] = max(affinity.get(key, 0.0), 1.0)
        mapped = _TOPIC_TO_CATEGORIES.get(key.lower())
        if mapped:
            for category in mapped:
                affinity[category] = max(affinity.get(category, 0.0), 0.95)
        else:
            # Treat unknown favorites as category names when they match.
            affinity[key] = max(affinity.get(key, 0.0), 0.85)
    return affinity


def trending_by_cluster(session: Session) -> dict[str, float]:
    from cluster_service import trending_score_normalized

    cutoff = int(time.time() * 1000) - TRENDING_LOOKBACK_MS
    clusters = (
        session.query(ArticleClusterRow)
        .filter(ArticleClusterRow.updated_at_epoch_millis >= cutoff)
        .all()
    )
    if not clusters:
        return {}
    return {cluster.id: trending_score_normalized(cluster) for cluster in clusters}


def source_trust_scores(session: Session) -> dict[str, float]:
    rows = session.query(SourceRow).all()
    return {row.id: float(row.trust_score or 0.7) for row in rows}


def location_match_score(article: ArticleRow, region: str) -> float:
    if not region:
        return 0.0
    if article.region == region:
        return 1.0
    if article.region == "global":
        return 0.35
    return 0.0


def log_feed_impression(
    session: Session,
    *,
    device_id: str,
    article_id: str,
    position: int,
    event_type: str = "impression",
    dwell_ms: int | None = None,
    ranking_variant: str | None = None,
) -> None:
    from models import FeedImpressionRow, now_ms

    if not device_id or device_id == "anonymous":
        return
    session.add(
        FeedImpressionRow(
            device_id=device_id,
            article_id=article_id,
            position=position,
            event_type=event_type,
            dwell_ms=dwell_ms,
            ranking_variant=ranking_variant,
            recorded_at_epoch_millis=now_ms(),
        )
    )
    session.commit()


def recently_seen_article_ids(
    session: Session,
    device_id: str,
    *,
    lookback_ms: int = SEEN_DEMOTE_LOOKBACK_MS,
) -> set[str]:
    """Article IDs this device viewed/learned/impressed recently — demote in feed."""
    if not device_id or device_id == "anonymous":
        return set()
    cutoff = int(time.time() * 1000) - lookback_ms
    seen: set[str] = set()
    event_rows = (
        session.query(UserEventRow.article_id)
        .filter(UserEventRow.device_id == device_id)
        .filter(UserEventRow.event_type.in_(SEEN_EVENT_TYPES))
        .filter(UserEventRow.recorded_at_epoch_millis >= cutoff)
        .distinct()
        .all()
    )
    seen.update(row[0] for row in event_rows if row[0])
    impression_rows = (
        session.query(FeedImpressionRow.article_id)
        .filter(FeedImpressionRow.device_id == device_id)
        .filter(FeedImpressionRow.recorded_at_epoch_millis >= cutoff)
        .distinct()
        .all()
    )
    seen.update(row[0] for row in impression_rows if row[0])
    return seen
