"""Group similar stories across sources."""

import hashlib
import math

from sqlalchemy.dialects.postgresql import insert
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


def _upsert_cluster(
    session: Session,
    *,
    cluster_id: str,
    canonical_headline: str,
) -> ArticleClusterRow:
    """Insert or bump an existing cluster (safe under concurrent publishers)."""
    now = now_ms()
    table = ArticleClusterRow.__table__
    stmt = (
        insert(ArticleClusterRow)
        .values(
            id=cluster_id,
            canonical_headline=canonical_headline[:200],
            source_count=1,
            trending_score=1.0,
            created_at_epoch_millis=now,
            updated_at_epoch_millis=now,
        )
        .on_conflict_do_update(
            index_elements=[table.c.id],
            set_={
                "source_count": table.c.source_count + 1,
                "updated_at_epoch_millis": now,
            },
        )
    )
    session.execute(stmt)
    session.flush()
    cluster = session.get(ArticleClusterRow, cluster_id)
    if cluster is None:
        # Extremely unlikely; fall back to a local row for trending math.
        cluster = ArticleClusterRow(
            id=cluster_id,
            canonical_headline=canonical_headline[:200],
            source_count=1,
            trending_score=1.0,
            created_at_epoch_millis=now,
            updated_at_epoch_millis=now,
        )
    cluster.trending_score = compute_trending_velocity(cluster, now=now)
    cluster.updated_at_epoch_millis = now
    return cluster


def assign_cluster(session: Session, article: ArticleRow) -> str:
    """Find or create a cluster for an article based on headline similarity."""
    normalized = normalize_headline(article.headline)
    cluster_id = _cluster_id_for_headline(article.headline)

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
            break

    _upsert_cluster(
        session,
        cluster_id=cluster_id,
        canonical_headline=normalized,
    )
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
