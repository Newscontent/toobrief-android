"""Group similar stories across sources."""

import hashlib
import time
import uuid

from sqlalchemy.orm import Session

from dedup import headline_similarity, normalize_headline
from models import ArticleClusterRow, ArticleRow, now_ms


def _cluster_id_for_headline(headline: str) -> str:
    normalized = normalize_headline(headline)
    return hashlib.sha256(normalized.encode("utf-8")).hexdigest()[:24]


def assign_cluster(session: Session, article: ArticleRow) -> str:
    """Find or create a cluster for an article based on headline similarity."""
    normalized = normalize_headline(article.headline)
    cluster_id = _cluster_id_for_headline(article.headline)
    existing_cluster = session.get(ArticleClusterRow, cluster_id)

    recent = (
        session.query(ArticleRow)
        .filter(ArticleRow.published_at_epoch_millis >= now_ms() - 7 * 24 * 60 * 60 * 1000)
        .limit(500)
        .all()
    )
    for row in recent:
        if headline_similarity(article.headline, row.headline) >= 0.88:
            cluster_id = row.cluster_id or _cluster_id_for_headline(row.headline)
            break

    if existing_cluster is None:
        session.add(
            ArticleClusterRow(
                id=cluster_id,
                canonical_headline=normalized[:200],
                source_count=1,
                trending_score=1.0,
                created_at_epoch_millis=now_ms(),
                updated_at_epoch_millis=now_ms(),
            )
        )
    else:
        existing_cluster.source_count = (existing_cluster.source_count or 0) + 1
        existing_cluster.trending_score = min(
            10.0, (existing_cluster.trending_score or 0) + 0.5
        )
        existing_cluster.updated_at_epoch_millis = now_ms()

    article.cluster_id = cluster_id
    return cluster_id
