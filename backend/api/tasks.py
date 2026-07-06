"""Celery tasks for ingest, publish, and ranking."""

import logging
import os

from celery_app import celery_app
from feed_cache import invalidate_feed_cache
from ingest import ingest_all_feeds
from models import ArticleRow, create_session_factory
from publish_service import publish_raw_articles
from analytics_service import source_trust_scores, trending_by_cluster
from ranking_service import compute_rank_score
from source_service import sync_sources_from_config

logger = logging.getLogger("trusted_news.tasks")

DATABASE_URL = os.getenv(
    "DATABASE_URL",
    "postgresql://news:news@postgres:5432/trusted_news",
)
SessionLocal = create_session_factory(DATABASE_URL)


@celery_app.task(name="tasks.run_ingest", bind=True, max_retries=2)
def run_ingest(self) -> dict:
    try:
        with SessionLocal() as session:
            sync_sources_from_config(session)
            inserted = ingest_all_feeds(session)
        invalidate_feed_cache()
        return {"inserted": inserted, "status": "ok"}
    except Exception as exc:
        logger.exception("Celery ingest failed")
        raise self.retry(exc=exc, countdown=60)


@celery_app.task(name="tasks.publish_pending_raw")
def publish_pending_raw() -> dict:
    with SessionLocal() as session:
        published = publish_raw_articles(session, limit=500)
    if published:
        invalidate_feed_cache()
    return {"published": published}


@celery_app.task(name="tasks.recompute_rankings")
def recompute_rankings() -> dict:
    updated = 0
    with SessionLocal() as session:
        rows = (
            session.query(ArticleRow)
            .filter(ArticleRow.publish_status == "published")
            .limit(2000)
            .all()
        )
        trust_map = source_trust_scores(session)
        trend_map = trending_by_cluster(session)
        for row in rows:
            row.rank_score = compute_rank_score(
                row,
                source_trust=trust_map.get(row.source_id or "", 0.7),
                trending=trend_map.get(row.cluster_id or "", 0.0),
            )
            updated += 1
        session.commit()
    return {"updated": updated}
