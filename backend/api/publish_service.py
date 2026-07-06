"""Publish pipeline: raw articles -> quality/cluster/AI -> articles table."""

import json
import logging
import time
from typing import Optional

import httpx
from sqlalchemy import text
from sqlalchemy.orm import Session

from ai_summary_service import enrich_article_metadata, enrich_article_tags_only
from analytics_service import source_trust_scores, trending_by_cluster
from breaking_news import maybe_notify_breaking_story
from cluster_service import assign_cluster
from dedup import canonicalize_url, is_duplicate_headline, normalize_headline
from models import AdminActionRow, ArticleRow, RawArticleRow, now_ms
from quality_service import evaluate_article
from ranking_service import compute_rank_score

logger = logging.getLogger("trusted_news.publish")

STALE_RAW_DAYS = 7


def save_raw_article(
    session: Session,
    article: ArticleRow,
    *,
    source_id: str,
    provider: str,
) -> RawArticleRow:
    canonical = canonicalize_url(article.original_url)
    raw_id = article.id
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
        payload_json=json.dumps({"headline": article.headline}),
        processed=False,
        fetched_at_epoch_millis=now_ms(),
    )
    session.merge(row)
    article.canonical_url = canonical
    article.source_id = source_id
    return row


def publish_raw_articles(
    session: Session,
    client: Optional[httpx.Client] = None,
    limit: int = 500,
) -> int:
    """Process unprocessed raw articles into published/pending articles."""
    own_client = client is None
    http = client or httpx.Client(timeout=30.0, follow_redirects=True)
    published = 0
    try:
        raw_rows = (
            session.query(RawArticleRow)
            .filter(RawArticleRow.processed.is_(False))
            .order_by(RawArticleRow.fetched_at_epoch_millis.desc())
            .limit(limit)
            .all()
        )
        if not raw_rows:
            return 0

        existing_headlines = [
            row.headline
            for row in session.query(ArticleRow.headline)
            .order_by(ArticleRow.published_at_epoch_millis.desc())
            .limit(1000)
            .all()
        ]

        trust_map = source_trust_scores(session)
        trend_map = trending_by_cluster(session)

        for raw in raw_rows:
            if is_duplicate_headline(raw.headline, existing_headlines):
                raw.processed = True
                continue

            words = len((raw.summary or raw.headline).split())
            reading_minutes = max(1, min(10, round(words / 200) or 1))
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
                language=raw.language,
                region=raw.region,
                source_id=raw.source_id,
                canonical_url=raw.canonical_url,
            )

            assign_cluster(session, article)
            quality = evaluate_article(article)

            if article.license == "MetadataOnly":
                summary, why, _tags, confidence = enrich_article_metadata(
                    http, article
                )
                if summary:
                    article.summary = summary
                if why:
                    article.why_it_matters = why
                quality = evaluate_article(article)
                article.ai_confidence = confidence or quality.ai_confidence
            elif article.license == "LicensedSummary":
                confidence = enrich_article_tags_only(http, article)
                article.ai_confidence = confidence or quality.ai_confidence
            else:
                article.ai_confidence = quality.ai_confidence

            trust = trust_map.get(article.source_id or "", 0.7)
            trend = trend_map.get(article.cluster_id or "", 0.0)
            article.rank_score = compute_rank_score(
                article, source_trust=trust, trending=trend
            )
            article.publish_status = (
                "published" if quality.auto_publish else "pending_review"
            )

            existing = session.get(ArticleRow, article.id)
            if existing is None:
                session.add(article)
                published += 1
            else:
                for field in (
                    "headline",
                    "summary",
                    "published_at_epoch_millis",
                    "image_url",
                    "category",
                    "cluster_id",
                    "publish_status",
                    "rank_score",
                    "ai_confidence",
                    "why_it_matters",
                    "location",
                    "tags",
                    "canonical_url",
                    "source_id",
                ):
                    setattr(existing, field, getattr(article, field))

            if article.publish_status == "pending_review":
                session.add(
                    AdminActionRow(
                        article_id=article.id,
                        action="queued_review",
                        actor="quality_service",
                        note=",".join(quality.reasons),
                        recorded_at_epoch_millis=now_ms(),
                    )
                )
            elif article.publish_status == "published" and existing is None:
                maybe_notify_breaking_story(session, article)

            existing_headlines.append(raw.headline)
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

        session.commit()
        _prune_old_raw(session)
        logger.info("Published %s articles from raw pipeline", published)
    finally:
        if own_client:
            http.close()
    return published


def _prune_old_raw(session: Session) -> None:
    cutoff = now_ms() - STALE_RAW_DAYS * 24 * 60 * 60 * 1000
    session.query(RawArticleRow).filter(
        RawArticleRow.fetched_at_epoch_millis < cutoff
    ).delete()
    session.commit()
