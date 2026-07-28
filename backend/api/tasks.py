"""Celery tasks for ingest, publish, and ranking."""

import logging
import os
import sys

# Ensure /app is importable when Celery changes cwd under thread pool.
_APP_DIR = os.path.dirname(os.path.abspath(__file__))
if _APP_DIR not in sys.path:
    sys.path.insert(0, _APP_DIR)

from celery_app import celery_app
from feed_cache import invalidate_feed_cache
from ingest import ingest_all_feeds
from models import ArticleRow, create_session_factory
from publish_service import auto_approve_stale_pending, publish_raw_articles
from push_digest_service import run_due_digests
from video_processor import process_pending_videos
from analytics_service import source_trust_scores, trending_by_cluster
from cluster_service import cluster_source_count_normalized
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
            videos_processed = process_pending_videos(session, limit=10)
        invalidate_feed_cache()
        return {
            "inserted": inserted,
            "videos_processed": videos_processed,
            "status": "ok",
        }
    except Exception as exc:
        logger.exception("Celery ingest failed")
        raise self.retry(exc=exc, countdown=60)


@celery_app.task(name="tasks.publish_pending_raw")
def publish_pending_raw() -> dict:
    with SessionLocal() as session:
        result = publish_raw_articles(session, limit=500)
    published = result.get("published", 0) if isinstance(result, dict) else result
    if published:
        invalidate_feed_cache()
    return result if isinstance(result, dict) else {"published": published}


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
            cluster_count = cluster_source_count_normalized(
                session, row.cluster_id or ""
            )
            row.rank_score = compute_rank_score(
                row,
                source_trust=trust_map.get(row.source_id or "", 0.7),
                trending=trend_map.get(row.cluster_id or "", 0.0),
                cluster_source_count=cluster_count,
                store_components=True,
            )
            updated += 1
        session.commit()
    if updated:
        invalidate_feed_cache()
    return {"updated": updated}


@celery_app.task(name="tasks.process_pending_videos")
def process_pending_videos_task() -> dict:
    with SessionLocal() as session:
        processed = process_pending_videos(session, limit=25)
    if processed:
        invalidate_feed_cache()
    return {"processed": processed}


@celery_app.task(name="tasks.auto_approve_stale_pending")
def auto_approve_stale_pending_task() -> dict:
    with SessionLocal() as session:
        approved = auto_approve_stale_pending(session)
    if approved:
        invalidate_feed_cache()
    return {"approved": approved}


@celery_app.task(name="tasks.send_scheduled_digests")
def send_scheduled_digests_task() -> dict:
    with SessionLocal() as session:
        result = run_due_digests(session)
        session.commit()
    logger.info(
        "Scheduled digests enabled=%s sent=%s skipped=%s",
        result.get("enabled"),
        len(result.get("sent") or []),
        result.get("skipped"),
    )
    return result
