"""Read models and aggregations for the admin dashboard."""

import time
from collections import Counter

from sqlalchemy import desc, func, or_
from sqlalchemy.orm import Session

from ingest_status import load_ingest_status
from admin_ops import article_admin_image_url
from models import (
    ApiUsageRow,
    ArticleRow,
    DeviceTokenRow,
    NotificationRow,
    RawArticleRow,
    SourceRow,
    UserEventRow,
)


def _ms(days: float = 0, hours: float = 0) -> int:
    return int(time.time() * 1000) - int((days * 24 + hours) * 3600 * 1000)


def get_dashboard_stats(session: Session) -> dict:
    now = int(time.time() * 1000)
    ingest = load_ingest_status()

    status_counts = dict(
        session.query(ArticleRow.publish_status, func.count(ArticleRow.id))
        .group_by(ArticleRow.publish_status)
        .all()
    )
    articles_24h = (
        session.query(func.count(ArticleRow.id))
        .filter(ArticleRow.published_at_epoch_millis >= _ms(hours=24))
        .scalar()
        or 0
    )
    articles_7d = (
        session.query(func.count(ArticleRow.id))
        .filter(ArticleRow.published_at_epoch_millis >= _ms(days=7))
        .scalar()
        or 0
    )
    raw_pending = (
        session.query(func.count(RawArticleRow.id))
        .filter(RawArticleRow.processed.is_(False))
        .scalar()
        or 0
    )
    device_count = session.query(func.count(DeviceTokenRow.id)).scalar() or 0
    events_24h = (
        session.query(UserEventRow.event_type, func.count(UserEventRow.id))
        .filter(UserEventRow.recorded_at_epoch_millis >= _ms(hours=24))
        .group_by(UserEventRow.event_type)
        .all()
    )
    event_map = {event_type: count for event_type, count in events_24h}

    sources = session.query(SourceRow).all()
    failing_sources = sum(
        1 for source in sources if source.enabled and (source.error_count or 0) >= 3
    )

    recent_usage = (
        session.query(ApiUsageRow)
        .order_by(desc(ApiUsageRow.recorded_at_epoch_millis))
        .limit(20)
        .all()
    )

    recent_articles = (
        session.query(ArticleRow)
        .order_by(desc(ArticleRow.published_at_epoch_millis))
        .limit(12)
        .all()
    )

    failing_source_rows = [
        {
            "id": source.id,
            "name": source.name,
            "providerName": source.provider_name,
            "errorCount": source.error_count,
        }
        for source in sources
        if source.enabled and (source.error_count or 0) >= 3
    ]

    return {
        "generatedAtEpochMillis": now,
        "articles": {
            "total": sum(status_counts.values()),
            "published": status_counts.get("published", 0),
            "pendingReview": status_counts.get("pending_review", 0),
            "rejected": status_counts.get("rejected", 0),
            "last24h": articles_24h,
            "last7d": articles_7d,
        },
        "rawQueuePending": raw_pending,
        "devices": device_count,
        "eventsLast24h": {
            "view": event_map.get("view", 0),
            "share": event_map.get("share", 0),
            "bookmark": event_map.get("bookmark", 0),
            "hide": event_map.get("hide", 0),
        },
        "sources": {
            "total": len(sources),
            "enabled": sum(1 for source in sources if source.enabled),
            "failing": failing_sources,
            "failingList": failing_source_rows,
        },
        "ingest": {
            "lastSuccessEpochMillis": ingest.last_success_epoch_ms,
            "lastInserted": ingest.last_inserted,
            "feedsOk": ingest.last_feeds_ok,
            "feedsFailed": ingest.last_feeds_failed,
            "lastError": ingest.last_error,
            "fetched": ingest.fetched,
            "duplicatesRemoved": ingest.duplicates_removed,
            "rawStaged": ingest.raw_staged,
            "published": ingest.published,
            "pendingReview": ingest.pending_review,
            "providerFetchCounts": ingest.provider_fetch_counts,
        },
        "recentApiUsage": [
            {
                "provider": row.provider,
                "sourceId": row.source_id,
                "articlesFetched": row.articles_fetched,
                "success": row.success,
                "errorMessage": row.error_message,
                "latencyMs": row.latency_ms,
                "recordedAtEpochMillis": row.recorded_at_epoch_millis,
            }
            for row in recent_usage
        ],
        "recentArticles": [
            {
                "id": row.id,
                "headline": row.headline,
                "publisherName": row.publisher_name,
                "category": row.category,
                "publishStatus": row.publish_status,
                "imageUrl": article_admin_image_url(row),
                "publishedAtEpochMillis": row.published_at_epoch_millis,
            }
            for row in recent_articles
        ],
    }


def list_articles(
    session: Session,
    *,
    page: int,
    page_size: int,
    publish_status: str = "",
    category: str = "",
    search: str = "",
) -> dict:
    query = session.query(ArticleRow)
    if publish_status:
        query = query.filter(ArticleRow.publish_status == publish_status)
    if category:
        query = query.filter(ArticleRow.category == category)
    if search.strip():
        needle = f"%{search.strip()}%"
        query = query.filter(
            or_(
                ArticleRow.headline.ilike(needle),
                ArticleRow.summary.ilike(needle),
                ArticleRow.publisher_name.ilike(needle),
            )
        )

    total = query.count()
    rows = (
        query.order_by(desc(ArticleRow.published_at_epoch_millis))
        .offset((page - 1) * page_size)
        .limit(page_size)
        .all()
    )
    return {
        "total": total,
        "page": page,
        "pageSize": page_size,
        "articles": [
            {
                "id": row.id,
                "headline": row.headline,
                "summary": row.summary[:200],
                "publisherName": row.publisher_name,
                "category": row.category,
                "publishStatus": row.publish_status,
                "rankScore": row.rank_score,
                "editorBoost": row.editor_boost,
                "publishedAtEpochMillis": row.published_at_epoch_millis,
                "region": row.region,
                "language": row.language,
                "imageUrl": article_admin_image_url(row),
                "originalUrl": row.original_url,
            }
            for row in rows
        ],
    }


def list_sources(session: Session) -> list[dict]:
    rows = session.query(SourceRow).order_by(SourceRow.name).all()
    return [
        {
            "id": row.id,
            "name": row.name,
            "sourceType": row.source_type,
            "providerName": row.provider_name,
            "enabled": row.enabled,
            "trustScore": row.trust_score,
            "errorCount": row.error_count,
            "totalArticlesFetched": row.total_articles_fetched,
            "lastSuccessAtEpochMillis": row.last_success_at_epoch_millis,
            "lastErrorAtEpochMillis": row.last_error_at_epoch_millis,
            "region": row.region,
            "language": row.language,
        }
        for row in rows
    ]


def update_source(
    session: Session,
    source_id: str,
    *,
    enabled: bool | None = None,
    trust_score: float | None = None,
) -> dict:
    row = session.get(SourceRow, source_id)
    if row is None:
        raise ValueError("Source not found")
    if enabled is not None:
        row.enabled = enabled
    if trust_score is not None:
        row.trust_score = max(0.0, min(1.0, trust_score))
    session.commit()
    return {"id": row.id, "enabled": row.enabled, "trustScore": row.trust_score}


def get_ingest_details(session: Session) -> dict:
    ingest = load_ingest_status()
    usage = (
        session.query(ApiUsageRow)
        .order_by(desc(ApiUsageRow.recorded_at_epoch_millis))
        .limit(50)
        .all()
    )
    return {
        "ingest": {
            "lastSuccessEpochMillis": ingest.last_success_epoch_ms,
            "lastInserted": ingest.last_inserted,
            "feedsOk": ingest.last_feeds_ok,
            "feedsFailed": ingest.last_feeds_failed,
            "lastError": ingest.last_error,
            "fetched": ingest.fetched,
            "duplicatesRemoved": ingest.duplicates_removed,
            "rawStaged": ingest.raw_staged,
            "published": ingest.published,
            "pendingReview": ingest.pending_review,
            "providerFetchCounts": ingest.provider_fetch_counts,
        },
        "apiUsage": [
            {
                "provider": row.provider,
                "sourceId": row.source_id,
                "articlesFetched": row.articles_fetched,
                "success": row.success,
                "errorMessage": row.error_message,
                "latencyMs": row.latency_ms,
                "recordedAtEpochMillis": row.recorded_at_epoch_millis,
            }
            for row in usage
        ],
    }


def get_analytics(session: Session) -> dict:
    cutoff = _ms(days=7)
    events = (
        session.query(UserEventRow.event_type, UserEventRow.article_id)
        .filter(UserEventRow.recorded_at_epoch_millis >= cutoff)
        .all()
    )
    event_counts = Counter(event_type for event_type, _ in events)
    article_ids = {article_id for _, article_id in events}
    category_counts: Counter[str] = Counter()
    if article_ids:
        categories = (
            session.query(ArticleRow.id, ArticleRow.category)
            .filter(ArticleRow.id.in_(article_ids))
            .all()
        )
        id_to_category = {article_id: category for article_id, category in categories}
        for _, article_id in events:
            category = id_to_category.get(article_id)
            if category:
                category_counts[category] += 1

    device_count = session.query(func.count(DeviceTokenRow.id)).scalar() or 0
    top_categories = [
        {"category": category, "events": count}
        for category, count in category_counts.most_common(10)
    ]
    return {
        "devices": device_count,
        "eventsLast7d": dict(event_counts),
        "topCategories": top_categories,
    }


def list_notifications(session: Session, limit: int = 50) -> list[dict]:
    rows = (
        session.query(NotificationRow)
        .order_by(desc(NotificationRow.created_at_epoch_millis))
        .limit(limit)
        .all()
    )
    return [
        {
            "id": row.id,
            "title": row.title,
            "body": row.body,
            "articleId": row.article_id,
            "sent": row.sent,
            "createdAtEpochMillis": row.created_at_epoch_millis,
        }
        for row in rows
    ]
