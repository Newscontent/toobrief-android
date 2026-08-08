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
        # Do not immediately re-fanout all providers after quota / rate-limit failures.
        message = str(exc).lower()
        if any(
            token in message
            for token in (
                "429",
                "rate limit",
                "too many requests",
                "quota",
                "limit exceeded",
                "cooling down",
            )
        ):
            logger.warning(
                "Skipping Celery ingest retry after rate-limit/quota failure: %s",
                exc,
            )
            return {
                "inserted": 0,
                "videos_processed": 0,
                "status": "rate_limited",
                "error": str(exc),
            }
        raise self.retry(exc=exc, countdown=60)


@celery_app.task(name="tasks.publish_pending_raw")
def publish_pending_raw() -> dict:
    # Keep batches small: AI enrichment can take tens of seconds per row.
    with SessionLocal() as session:
        result = publish_raw_articles(session, limit=40)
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


@celery_app.task(name="tasks.publish_scheduled_editorial")
def publish_scheduled_editorial_task() -> dict:
    from editorial_service import publish_due_scheduled

    with SessionLocal() as session:
        published = publish_due_scheduled(session)
    if published:
        invalidate_feed_cache()
    return {"published": published}


@celery_app.task(name="tasks.editorial_performance_digest")
def editorial_performance_digest_task() -> dict:
    """Weekly editorial performance snapshot (logged; email hook optional later)."""
    from editorial_service import editorial_performance

    with SessionLocal() as session:
        report = editorial_performance(session, days=7)
    top = sorted(
        report.get("articles") or [],
        key=lambda a: (a.get("views", 0) + a.get("shares", 0)),
        reverse=True,
    )[:10]
    logger.info(
        "Editorial weekly digest: %s articles, top=%s",
        len(report.get("articles") or []),
        [(a.get("headline"), a.get("views"), a.get("shares")) for a in top],
    )
    return {"articleCount": len(report.get("articles") or []), "top": top}


@celery_app.task(name="tasks.rescue_low_quality_heroes")
def rescue_low_quality_heroes_task(limit: int = 80) -> dict:
    """Re-resolve heroes for published rows with missing/dead/unmirrored images.

    Publisher-agnostic: any recent article whose hero is missing, generic, or
    only a hotlink (no hosted mirror) gets a fresh page scrape + URL variants.
    """
    import time

    import httpx
    from feed_quality import has_real_hero_image
    from hero_image import resolve_and_apply_hero, verify_image_url
    from image_cache import invalidate_article_image
    from image_resolver import (
        IMAGE_FETCH_USER_AGENT,
        image_url_variants,
        is_generic_publisher_image_url,
    )

    cutoff = int(time.time() * 1000) - (72 * 60 * 60 * 1000)
    rescued = 0
    checked = 0
    with SessionLocal() as session:
        rows = (
            session.query(ArticleRow)
            .filter(ArticleRow.publish_status == "published")
            .filter(ArticleRow.license == "LicensedSummary")
            .filter(ArticleRow.published_at_epoch_millis >= cutoff)
            .order_by(ArticleRow.published_at_epoch_millis.desc())
            .limit(max(10, min(int(limit or 80), 200)))
            .all()
        )
        with httpx.Client(
            follow_redirects=True,
            timeout=20.0,
            headers={"User-Agent": IMAGE_FETCH_USER_AGENT},
        ) as client:
            for row in rows:
                checked += 1
                image = (row.image_url or "").strip()
                hosted = (getattr(row, "hosted_image_url", None) or "").strip()
                needs = not has_real_hero_image(row)
                if not needs and image and is_generic_publisher_image_url(image):
                    needs = True
                if not needs and image and not hosted:
                    # Hotlink-only: confirm it still downloads; if dead, rescue.
                    ok = False
                    for variant in image_url_variants(image, row.original_url):
                        verified = verify_image_url(
                            client, variant, referer=row.original_url
                        )
                        if verified and verified.downloadable:
                            ok = True
                            if variant != image:
                                row.image_url = variant
                                needs = True  # re-apply to mirror
                            break
                    if not ok:
                        needs = True
                if not needs:
                    continue
                try:
                    before = row.image_url
                    resolved = resolve_and_apply_hero(client, row)
                    if resolved:
                        if row.image_url != before:
                            invalidate_article_image(row.id)
                        rescued += 1
                except Exception as exc:
                    logger.debug("Hero rescue failed for %s: %s", row.id, exc)
        session.commit()
    if rescued:
        invalidate_feed_cache()
    logger.info("Hero rescue checked=%s rescued=%s", checked, rescued)
    return {"checked": checked, "rescued": rescued}
