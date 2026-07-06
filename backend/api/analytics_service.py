"""Derive ranking signals from user_events, clusters, and sources."""

import time
from collections import Counter

from sqlalchemy import desc, func
from sqlalchemy.orm import Session

from models import ArticleClusterRow, ArticleRow, SourceRow, UserEventRow

INTEREST_LOOKBACK_MS = 30 * 24 * 60 * 60 * 1000
TRENDING_LOOKBACK_MS = 6 * 60 * 60 * 1000


def user_interest_by_device(session: Session, device_id: str) -> dict[str, float]:
    if not device_id or device_id == "anonymous":
        return {}
    cutoff = int(time.time() * 1000) - INTEREST_LOOKBACK_MS
    rows = (
        session.query(ArticleRow.category, UserEventRow.event_type)
        .join(UserEventRow, UserEventRow.article_id == ArticleRow.id)
        .filter(UserEventRow.device_id == device_id)
        .filter(UserEventRow.recorded_at_epoch_millis >= cutoff)
        .filter(UserEventRow.event_type.in_(["view", "bookmark", "share"]))
        .all()
    )
    if not rows:
        return {}
    weights = {"view": 1.0, "bookmark": 2.0, "share": 2.5}
    scores: Counter[str] = Counter()
    for category, event_type in rows:
        scores[category] += weights.get(event_type, 1.0)
    max_score = max(scores.values()) if scores else 1.0
    return {category: min(1.0, score / max_score) for category, score in scores.items()}


def trending_by_cluster(session: Session) -> dict[str, float]:
    cutoff = int(time.time() * 1000) - TRENDING_LOOKBACK_MS
    clusters = (
        session.query(ArticleClusterRow)
        .filter(ArticleClusterRow.updated_at_epoch_millis >= cutoff)
        .all()
    )
    if not clusters:
        return {}
    max_trend = max((cluster.trending_score or 0.0) for cluster in clusters) or 1.0
    return {
        cluster.id: min(1.0, (cluster.trending_score or 0.0) / max_trend)
        for cluster in clusters
    }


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
