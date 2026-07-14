"""Group similar stories across sources."""

import hashlib
import math

from sqlalchemy.orm import Session

from dedup import headline_similarity, normalize_headline
from models import ArticleClusterRow, ArticleRow, now_ms

CLUSTER_VELOCITY_WINDOW_MS = 6 * 60 * 60 * 1000


def _cluster_id_for_headline(headline: str) -> str:
    normalized = normalize_headline(headline)
    return hashlib.sha256(normalized.encode("utf-8")).hexdigest()[:24]


def compute_trending_velocity(
    cluster: ArticleClusterRow, now: int | None = None
) -> float:
    """Velocity-based trending with exponential decay."""
    now_ms_val = now or now_ms()
    age_hours = max(0.25, (now_ms_val - cluster.created_at_epoch_millis) / 3_600_000)
    source_count = max(1, cluster.source_count or 1)
    recent_boost = min(1.0, source_count / 10.0)
    velocity = recent_boost / math.sqrt(age_hours)
    decay = math.exp(-age_hours / 24.0)
    raw = velocity * decay * 10.0
    return min(10.0, raw)


def trending_score_normalized(cluster: ArticleClusterRow) -> float:
    return min(1.0, compute_trending_velocity(cluster) / 10.0)


def assign_cluster(session: Session, article: ArticleRow) -> str:
    """Find or create a cluster for an article based on headline similarity."""
    normalized = normalize_headline(article.headline)
    cluster_id = _cluster_id_for_headline(article.headline)
    existing_cluster = session.get(ArticleClusterRow, cluster_id)

    recent = (
        session.query(ArticleRow)
        .filter(
            ArticleRow.published_at_epoch_millis >= now_ms() - 7 * 24 * 60 * 60 * 1000
        )
        .limit(500)
        .all()
    )
    for row in recent:
        if headline_similarity(article.headline, row.headline) >= 0.88:
            cluster_id = row.cluster_id or _cluster_id_for_headline(row.headline)
            existing_cluster = session.get(ArticleClusterRow, cluster_id)
            break

    if existing_cluster is None:
        session.add(
            ArticleClusterRow(
                id=cluster_id,
                canonical_headline=normalized[:200],
                source_count=1,
                trending_score=compute_trending_velocity(
                    ArticleClusterRow(
                        id=cluster_id,
                        canonical_headline=normalized[:200],
                        source_count=1,
                        trending_score=1.0,
                        created_at_epoch_millis=now_ms(),
                        updated_at_epoch_millis=now_ms(),
                    )
                ),
                created_at_epoch_millis=now_ms(),
                updated_at_epoch_millis=now_ms(),
            )
        )
    else:
        existing_cluster.source_count = (existing_cluster.source_count or 0) + 1
        existing_cluster.trending_score = compute_trending_velocity(existing_cluster)
        existing_cluster.updated_at_epoch_millis = now_ms()

    article.cluster_id = cluster_id
    return cluster_id


def cluster_source_count_normalized(session: Session, cluster_id: str) -> float:
    if not cluster_id:
        return 0.0
    cluster = session.get(ArticleClusterRow, cluster_id)
    if cluster is None:
        return 0.0
    return min(1.0, (cluster.source_count or 1) / 10.0)


def is_cluster_duplicate(session: Session, article: ArticleRow) -> bool:
    """Return True if cluster already has a better canonical article."""
    if not article.cluster_id:
        return False
    existing = (
        session.query(ArticleRow)
        .filter(ArticleRow.cluster_id == article.cluster_id)
        .filter(ArticleRow.publish_status == "published")
        .order_by(ArticleRow.rank_score.desc())
        .first()
    )
    if existing is None or existing.id == article.id:
        return False
    if headline_similarity(article.headline, existing.headline) >= 0.88:
        return True
    return False
