"""Derive ranking signals from user_events, clusters, and sources."""

import json
import time
from collections import Counter

from sqlalchemy import desc, func
from sqlalchemy.orm import Session

from models import ArticleClusterRow, ArticleRow, SourceRow, UserEventRow, tags_from_json
from user_profile_service import favorite_topics_for_device

INTEREST_LOOKBACK_MS = 30 * 24 * 60 * 60 * 1000
TRENDING_LOOKBACK_MS = 6 * 60 * 60 * 1000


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
        session.query(ArticleRow.category, UserEventRow.event_type, UserEventRow.metadata_json)
        .join(UserEventRow, UserEventRow.article_id == ArticleRow.id)
        .filter(UserEventRow.device_id == device_id)
        .filter(UserEventRow.recorded_at_epoch_millis >= cutoff)
        .filter(
            UserEventRow.event_type.in_(
                ["view", "bookmark", "share", "video_view"]
            )
        )
        .all()
    )
    if not rows:
        return {}
    weights = {"view": 1.0, "bookmark": 2.0, "share": 2.5, "video_view": 1.5}
    scores: Counter[str] = Counter()
    for category, event_type, metadata_json in rows:
        weight = weights.get(event_type, 1.0)
        meta = _parse_metadata(metadata_json)
        dwell_ms = int(meta.get("durationMs") or meta.get("dwellMs") or 0)
        if dwell_ms >= 2000:
            weight *= min(2.0, 1.0 + dwell_ms / 10_000)
        scores[category] += weight
    max_score = max(scores.values()) if scores else 1.0
    return {category: min(1.0, score / max_score) for category, score in scores.items()}


def topic_affinity_by_device(session: Session, device_id: str) -> dict[str, float]:
    topics = favorite_topics_for_device(session, device_id)
    if not topics:
        return {}
    return {topic: 1.0 for topic in topics}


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
