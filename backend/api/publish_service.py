"""Publish pipeline: raw articles -> quality/cluster/AI -> articles table."""

import json
import logging
import os
from typing import Optional

import httpx
from sqlalchemy import desc, text
from sqlalchemy.orm import Session

from ai_summary_service import (
    enrich_article_metadata,
    enrich_article_tags_only,
    enrich_licensed_article,
)
from analytics_service import source_trust_scores, trending_by_cluster
from breaking_news import maybe_notify_breaking_story
from cluster_service import (
    assign_cluster,
    cluster_source_count_normalized,
    is_cluster_duplicate,
)
from dedup import canonicalize_url, is_duplicate_headline
from models import AdminActionRow, ArticleClusterRow, ArticleRow, RawArticleRow, now_ms
from quality_service import evaluate_article
from ranking_service import compute_importance_score, compute_rank_score

logger = logging.getLogger("trusted_news.publish")

STALE_RAW_DAYS = 7
AI_ENRICHMENT_ENABLED = os.getenv("AI_ENRICHMENT_ENABLED", "true").lower() in {
    "1",
    "true",
    "yes",
}
OG_PUBLISH_BACKFILL_LIMIT = max(10, int(os.getenv("OG_PUBLISH_BACKFILL_LIMIT", "30")))


def _normalize_raw_language(value: str | None) -> str:
    from content_language import normalize_language_code

    return normalize_language_code(value, "en")


def save_raw_article(
    session: Session,
    article: ArticleRow,
    *,
    source_id: str,
    provider: str,
) -> RawArticleRow:
    canonical = canonicalize_url(article.original_url)
    raw_id = article.id
    existing = session.get(RawArticleRow, raw_id)
    if existing is not None:
        # Already staged — keep first row; still attach ids on the ArticleRow.
        article.canonical_url = existing.canonical_url or canonical
        article.source_id = existing.source_id or source_id
        return existing

    row = RawArticleRow(
        id=raw_id,
        source_id=source_id,
        provider=provider,
        headline=article.headline,
        summary=article.summary,
        original_url=article.original_url,
        canonical_url=canonical,
        publisher_id=article.publisher_id,
        publisher_name=article.publisher_name,
        publisher_home_url=article.publisher_home_url,
        published_at_epoch_millis=article.published_at_epoch_millis,
        category=article.category,
        image_url=article.image_url,
        license=article.license,
        language=article.language,
        region=article.region,
        payload_json=json.dumps(
            {
                "headline": article.headline,
                "media_type": getattr(article, "media_type", None) or "image",
                "video_url": getattr(article, "video_url", None),
                "video_mime_type": getattr(article, "video_mime_type", None),
                "poster_url": getattr(article, "poster_url", None),
            }
        ),
        processed=False,
        fetched_at_epoch_millis=now_ms(),
    )
    session.add(row)
    article.canonical_url = canonical
    article.source_id = source_id
    return row


def _cluster_headlines(session: Session) -> list[str]:
    clusters = (
        session.query(ArticleClusterRow.canonical_headline)
        .order_by(ArticleClusterRow.updated_at_epoch_millis.desc())
        .limit(500)
        .all()
    )
    return [headline for (headline,) in clusters if headline]


def publish_raw_articles(
    session: Session,
    client: Optional[httpx.Client] = None,
    limit: int = 500,
) -> dict[str, int]:
    """Process unprocessed raw articles into published/pending articles."""
    own_client = client is None
    http = client or httpx.Client(timeout=30.0, follow_redirects=True)
    published = 0
    pending_review = 0
    skipped = 0
    og_backfill_remaining = OG_PUBLISH_BACKFILL_LIMIT
    try:
        raw_rows = (
            session.query(RawArticleRow)
            .filter(RawArticleRow.processed.is_(False))
            .order_by(RawArticleRow.fetched_at_epoch_millis.desc())
            .limit(limit)
            .all()
        )
        if not raw_rows:
            return {"published": 0, "pending_review": 0, "skipped": 0}

        cluster_headlines = _cluster_headlines(session)
        existing_headlines = [
            row.headline
            for row in session.query(ArticleRow.headline)
            .order_by(ArticleRow.published_at_epoch_millis.desc())
            .limit(1000)
            .all()
        ]
        compare_headlines = cluster_headlines + existing_headlines

        trust_map = source_trust_scores(session)
        trend_map = trending_by_cluster(session)

        for raw in raw_rows:
            try:
                with session.begin_nested():
                    result = _publish_one_raw(
                        session,
                        http,
                        raw,
                        compare_headlines=compare_headlines,
                        trust_map=trust_map,
                        trend_map=trend_map,
                        og_backfill_remaining=og_backfill_remaining,
                    )
                if result["status"] == "published":
                    published += 1
                elif result["status"] == "pending_review":
                    pending_review += 1
                else:
                    skipped += 1
                og_backfill_remaining = result["og_backfill_remaining"]
                if result.get("headline"):
                    compare_headlines.append(result["headline"])
                # Notify after the savepoint exits — queue_notification commits
                # and must not run inside begin_nested().
                notify_article = result.get("notify_article")
                if notify_article is not None:
                    try:
                        maybe_notify_breaking_story(session, notify_article)
                    except Exception as notify_exc:
                        logger.warning(
                            "Breaking notify failed for %s: %s",
                            getattr(notify_article, "id", None),
                            notify_exc,
                        )
            except Exception as exc:
                skipped += 1
                logger.warning(
                    "Skipping raw article %s (%s): %s",
                    raw.id,
                    (raw.publisher_name or "")[:40],
                    exc,
                )
                try:
                    with session.begin_nested():
                        raw.processed = True
                except Exception:
                    session.expire(raw)

            # Persist in chunks so long AI enrichment runs don't hold 500 rows
            # uncommitted (and so progress survives worker restarts).
            done = published + pending_review + skipped
            if done and done % 10 == 0:
                session.commit()

        session.commit()
        _prune_old_raw(session)
        logger.info(
            "Published %s articles, %s pending review, %s skipped from raw pipeline",
            published,
            pending_review,
            skipped,
        )
    finally:
        if own_client:
            http.close()
    return {
        "published": published,
        "pending_review": pending_review,
        "skipped": skipped,
    }


def _publish_one_raw(
    session: Session,
    http: httpx.Client,
    raw: RawArticleRow,
    *,
    compare_headlines: list[str],
    trust_map: dict,
    trend_map: dict,
    og_backfill_remaining: int,
) -> dict:
    if is_duplicate_headline(raw.headline, compare_headlines):
        raw.processed = True
        return {
            "status": "duplicate",
            "og_backfill_remaining": og_backfill_remaining,
            "headline": None,
            "notify_article": None,
        }

    words = len((raw.summary or raw.headline).split())
    reading_minutes = max(1, min(10, round(words / 200) or 1))
    payload = {}
    try:
        payload = json.loads(raw.payload_json or "{}")
    except json.JSONDecodeError:
        payload = {}
    article = ArticleRow(
        id=raw.id,
        headline=raw.headline,
        summary=raw.summary,
        original_url=raw.original_url,
        publisher_id=raw.publisher_id,
        publisher_name=raw.publisher_name,
        publisher_home_url=raw.publisher_home_url,
        published_at_epoch_millis=raw.published_at_epoch_millis,
        category=raw.category,
        reading_time_minutes=reading_minutes,
        image_url=raw.image_url,
        license=raw.license,
        language=_normalize_raw_language(raw.language),
        region=raw.region,
        source_id=raw.source_id,
        canonical_url=raw.canonical_url,
        media_type=str(payload.get("media_type") or "image"),
        video_url=payload.get("video_url"),
        video_mime_type=payload.get("video_mime_type"),
        poster_url=payload.get("poster_url"),
    )

    assign_cluster(session, article)
    if is_cluster_duplicate(session, article):
        raw.processed = True
        return {
            "status": "duplicate",
            "og_backfill_remaining": og_backfill_remaining,
            "headline": raw.headline,
            "notify_article": None,
        }

    from image_resolver import is_generic_publisher_image_url

    needs_image = not article.image_url or is_generic_publisher_image_url(
        article.image_url
    )
    if needs_image and og_backfill_remaining > 0:
        from ingest import resolve_article_image_url

        og_backfill_remaining -= 1
        resolve_article_image_url(session, http, article)

    quality = evaluate_article(article)

    if article.license == "MetadataOnly":
        summary, why, _tags, confidence = enrich_article_metadata(http, article)
        if summary:
            article.summary = summary
        if why:
            article.why_it_matters = why
        quality = evaluate_article(article)
        article.ai_confidence = confidence or quality.ai_confidence
    elif article.license == "LicensedSummary" and AI_ENRICHMENT_ENABLED:
        confidence = enrich_licensed_article(http, article)
        article.ai_confidence = confidence or quality.ai_confidence
        quality = evaluate_article(article)
    elif article.license == "LicensedSummary":
        confidence = enrich_article_tags_only(http, article)
        article.ai_confidence = confidence or quality.ai_confidence
    else:
        article.ai_confidence = quality.ai_confidence

    trust = trust_map.get(article.source_id or "", 0.7)
    trend = trend_map.get(article.cluster_id or "", 0.0)
    cluster_count = cluster_source_count_normalized(session, article.cluster_id or "")
    article.importance_score = compute_importance_score(
        article,
        source_trust=trust,
        quality_score=quality.score,
        cluster_source_count=cluster_count,
    )
    article.rank_score = compute_rank_score(
        article,
        source_trust=trust,
        trending=trend,
        quality_score=quality.score,
        cluster_source_count=cluster_count,
        store_components=True,
    )
    article.publish_status = "published" if quality.auto_publish else "pending_review"

    existing = session.get(ArticleRow, article.id)
    if existing is None:
        session.add(article)
        status = article.publish_status
    else:
        for field in (
            "headline",
            "summary",
            "published_at_epoch_millis",
            "image_url",
            "thumbnail_url",
            "hosted_image_url",
            "category",
            "cluster_id",
            "publish_status",
            "rank_score",
            "importance_score",
            "rank_components",
            "ai_confidence",
            "why_it_matters",
            "takeaways",
            "quiz_prompt",
            "quiz_options",
            "quiz_answer_index",
            "location",
            "tags",
            "canonical_url",
            "source_id",
            "media_type",
            "video_url",
            "video_mime_type",
            "poster_url",
            "image_aspect_ratio",
        ):
            setattr(existing, field, getattr(article, field))
        status = "updated"

    if article.publish_status == "pending_review" and existing is None:
        session.add(
            AdminActionRow(
                article_id=article.id,
                action="queued_review",
                actor="quality_service",
                note=",".join(quality.reasons),
                recorded_at_epoch_millis=now_ms(),
            )
        )
        notify_article = None
    elif article.publish_status == "published" and existing is None:
        importance = (article.importance_score or 0.0) * 100
        notify_article = article if importance >= 90 else None
    else:
        notify_article = None

    raw.processed = True
    try:
        session.execute(
            text(
                """
                UPDATE articles SET search_vector = to_tsvector(
                  'english',
                  coalesce(headline, '') || ' ' ||
                  coalesce(summary, '') || ' ' ||
                  coalesce(publisher_name, '')
                ) WHERE id = :article_id
                """
            ),
            {"article_id": article.id},
        )
    except Exception:
        pass

    return {
        "status": status if status in {"published", "pending_review"} else status,
        "og_backfill_remaining": og_backfill_remaining,
        "headline": raw.headline,
        "notify_article": notify_article,
    }


def auto_approve_stale_pending(
    session: Session,
    *,
    max_age_hours: int = 2,
    min_score: float = 0.70,
    limit: int = 200,
) -> int:
    """Publish pending_review articles older than max_age_hours when quality is acceptable."""
    from quality_service import evaluate_article

    cutoff = now_ms() - max_age_hours * 60 * 60 * 1000
    rows = (
        session.query(ArticleRow)
        .filter(ArticleRow.publish_status == "pending_review")
        .filter(ArticleRow.published_at_epoch_millis < cutoff)
        .order_by(desc(ArticleRow.published_at_epoch_millis))
        .limit(limit)
        .all()
    )
    approved = 0
    for row in rows:
        quality = evaluate_article(row)
        # Still require a real hero image before promoting to the public feed.
        from image_resolver import is_generic_publisher_image_url

        image = (row.image_url or "").strip()
        has_hero = bool(image) and not is_generic_publisher_image_url(image)
        if (
            quality.score >= min_score
            and has_hero
            and row.headline
            and row.original_url.startswith("http")
        ):
            row.publish_status = "published"
            row.ai_confidence = quality.ai_confidence
            approved += 1
    if approved:
        session.commit()
    return approved


def _prune_old_raw(session: Session) -> None:
    cutoff = now_ms() - STALE_RAW_DAYS * 24 * 60 * 60 * 1000
    session.query(RawArticleRow).filter(
        RawArticleRow.fetched_at_epoch_millis < cutoff
    ).delete()
    session.commit()
