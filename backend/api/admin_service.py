"""Read models and aggregations for the admin dashboard."""

import time
from collections import Counter

from sqlalchemy import desc, func, or_
from sqlalchemy.orm import Session

from ingest_status import load_ingest_status
from admin_ops import (
    article_admin_image_url,
    get_ops_health,
    get_providers_status,
)
from models import (
    AdminActionRow,
    ApiUsageRow,
    ArticleRow,
    DeviceTokenRow,
    FeedImpressionRow,
    NotificationRow,
    RawArticleRow,
    SourceRow,
    UserEventRow,
)


def _ms(days: float = 0, hours: float = 0) -> int:
    return int(time.time() * 1000) - int((days * 24 + hours) * 3600 * 1000)


def _device_created_col():
    return func.coalesce(
        DeviceTokenRow.created_at_epoch_millis,
        DeviceTokenRow.updated_at_epoch_millis,
    )


def _utc_day_start_ms(epoch_ms: int) -> int:
    return epoch_ms - (epoch_ms % 86_400_000)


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

    recent_actions = (
        session.query(AdminActionRow)
        .order_by(desc(AdminActionRow.recorded_at_epoch_millis))
        .limit(20)
        .all()
    )
    action_article_ids = {row.article_id for row in recent_actions}
    headlines: dict = {}
    if action_article_ids:
        headlines = dict(
            session.query(ArticleRow.id, ArticleRow.headline)
            .filter(ArticleRow.id.in_(action_article_ids))
            .all()
        )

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
        "recentActions": [
            {
                "articleId": row.article_id,
                "headline": headlines.get(row.article_id),
                "action": row.action,
                "actor": row.actor,
                "note": row.note,
                "recordedAtEpochMillis": row.recorded_at_epoch_millis,
            }
            for row in recent_actions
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
    push = get_notification_stats(session)
    growth = _growth_snapshot(session)
    return {
        "devices": device_count,
        "eventsLast7d": dict(event_counts),
        "topCategories": top_categories,
        "push": {
            "fcmConfigured": push["fcmConfigured"],
            "devicesTotal": push["devicesTotal"],
            "pushesSent24h": push["pushesSent24h"],
            "pushesSent7d": push["pushesSent7d"],
            "pushesSent": push["pushesSent"],
        },
        "growth": {
            "newDevices24h": growth["newDevices24h"],
            "newDevices7d": growth["newDevices7d"],
            "dau": growth["dau"],
            "wau": growth["wau"],
        },
        "series14d": _daily_series(session, days=14),
        "impressions": _impression_aggregates(session),
    }


def _growth_snapshot(session: Session) -> dict:
    created = _device_created_col()
    devices_total = session.query(func.count(DeviceTokenRow.id)).scalar() or 0
    new_24h = (
        session.query(func.count(DeviceTokenRow.id))
        .filter(created >= _ms(hours=24))
        .scalar()
        or 0
    )
    new_7d = (
        session.query(func.count(DeviceTokenRow.id))
        .filter(created >= _ms(days=7))
        .scalar()
        or 0
    )
    dau = (
        session.query(func.count(func.distinct(UserEventRow.device_id)))
        .filter(UserEventRow.recorded_at_epoch_millis >= _ms(hours=24))
        .scalar()
        or 0
    )
    wau = (
        session.query(func.count(func.distinct(UserEventRow.device_id)))
        .filter(UserEventRow.recorded_at_epoch_millis >= _ms(days=7))
        .scalar()
        or 0
    )
    events_24h = (
        session.query(UserEventRow.event_type, func.count(UserEventRow.id))
        .filter(UserEventRow.recorded_at_epoch_millis >= _ms(hours=24))
        .group_by(UserEventRow.event_type)
        .all()
    )
    top_rows = (
        session.query(
            UserEventRow.article_id,
            func.count(UserEventRow.id).label("events"),
        )
        .filter(UserEventRow.recorded_at_epoch_millis >= _ms(hours=24))
        .group_by(UserEventRow.article_id)
        .order_by(desc("events"))
        .limit(8)
        .all()
    )
    article_ids = [aid for aid, _ in top_rows]
    article_headlines: dict = {}
    if article_ids:
        article_headlines = dict(
            session.query(ArticleRow.id, ArticleRow.headline)
            .filter(ArticleRow.id.in_(article_ids))
            .all()
        )
    return {
        "devicesTotal": int(devices_total),
        "newDevices24h": int(new_24h),
        "newDevices7d": int(new_7d),
        "dau": int(dau),
        "wau": int(wau),
        "eventsLast24h": {
            event_type: int(count) for event_type, count in events_24h
        },
        "topArticles24h": [
            {
                "articleId": aid,
                "headline": article_headlines.get(aid) or aid,
                "events": int(count),
            }
            for aid, count in top_rows
        ],
    }


def _daily_series(session: Session, days: int = 14) -> dict:
    now = int(time.time() * 1000)
    day0 = _utc_day_start_ms(now)
    created = _device_created_col()
    new_devices = []
    dau_series = []
    impressions = []
    for offset in range(days - 1, -1, -1):
        start = day0 - offset * 86_400_000
        end = start + 86_400_000
        new_count = (
            session.query(func.count(DeviceTokenRow.id))
            .filter(created >= start, created < end)
            .scalar()
            or 0
        )
        dau = (
            session.query(func.count(func.distinct(UserEventRow.device_id)))
            .filter(
                UserEventRow.recorded_at_epoch_millis >= start,
                UserEventRow.recorded_at_epoch_millis < end,
            )
            .scalar()
            or 0
        )
        imp_count = (
            session.query(func.count(FeedImpressionRow.id))
            .filter(
                FeedImpressionRow.recorded_at_epoch_millis >= start,
                FeedImpressionRow.recorded_at_epoch_millis < end,
            )
            .scalar()
            or 0
        )
        avg_dwell = (
            session.query(func.avg(FeedImpressionRow.dwell_ms))
            .filter(
                FeedImpressionRow.recorded_at_epoch_millis >= start,
                FeedImpressionRow.recorded_at_epoch_millis < end,
                FeedImpressionRow.dwell_ms.isnot(None),
            )
            .scalar()
        )
        label = time.strftime("%Y-%m-%d", time.gmtime(start / 1000))
        new_devices.append({"day": label, "count": int(new_count)})
        dau_series.append({"day": label, "count": int(dau)})
        impressions.append(
            {
                "day": label,
                "count": int(imp_count),
                "avgDwellMs": round(float(avg_dwell), 1) if avg_dwell else None,
            }
        )
    return {
        "newDevices": new_devices,
        "dau": dau_series,
        "impressions": impressions,
    }


def _impression_aggregates(session: Session) -> dict:
    cutoff = _ms(days=7)
    total = (
        session.query(func.count(FeedImpressionRow.id))
        .filter(FeedImpressionRow.recorded_at_epoch_millis >= cutoff)
        .scalar()
        or 0
    )
    avg_dwell = (
        session.query(func.avg(FeedImpressionRow.dwell_ms))
        .filter(
            FeedImpressionRow.recorded_at_epoch_millis >= cutoff,
            FeedImpressionRow.dwell_ms.isnot(None),
        )
        .scalar()
    )
    return {
        "impressionsLast7d": int(total),
        "avgDwellMsLast7d": round(float(avg_dwell), 1) if avg_dwell else None,
    }


def get_cockpit(session: Session) -> dict:
    health = get_ops_health(session)
    providers = get_providers_status(session)
    growth = _growth_snapshot(session)
    push = get_notification_stats(session)
    ingest = load_ingest_status()
    raw_pending = (
        session.query(func.count(RawArticleRow.id))
        .filter(RawArticleRow.processed.is_(False))
        .scalar()
        or 0
    )

    attention: list[dict] = []
    checks = health.get("checks") or {}
    celery = checks.get("celery") or {}
    if celery.get("status") == "down":
        attention.append(
            {
                "id": "celery-down",
                "severity": "error",
                "message": "Celery workers not responding",
                "action": None,
            }
        )
    fcm = checks.get("fcm") or {}
    if not fcm.get("configured"):
        attention.append(
            {
                "id": "fcm-off",
                "severity": "warn",
                "message": "FCM is not configured",
                "action": None,
            }
        )
    ingest_check = checks.get("ingest") or {}
    if ingest_check.get("status") in {"down", "degraded"}:
        attention.append(
            {
                "id": "ingest-stale",
                "severity": "error"
                if ingest_check.get("status") == "down"
                else "warn",
                "message": f"Ingest {ingest_check.get('status')}"
                + (f": {ingest.last_error}" if ingest.last_error else ""),
                "action": "run_ingest",
            }
        )
    for provider in providers.get("providers") or []:
        if provider.get("autoDisabled") or (
            provider.get("status") == "down" and not provider.get("enabled")
        ):
            attention.append(
                {
                    "id": f"provider-{provider['provider']}",
                    "severity": "error",
                    "message": f"Provider {provider['provider']} disabled/down",
                    "action": "enable_provider",
                    "provider": provider["provider"],
                }
            )
        elif provider.get("status") == "down":
            attention.append(
                {
                    "id": f"provider-failing-{provider['provider']}",
                    "severity": "warn",
                    "message": f"Provider {provider['provider']} failing",
                    "action": "disable_provider",
                    "provider": provider["provider"],
                }
            )

    disabled_count = sum(
        1
        for p in (providers.get("providers") or [])
        if p.get("autoDisabled") or p.get("status") == "disabled"
    )
    down_count = sum(
        1 for p in (providers.get("providers") or []) if p.get("status") == "down"
    )

    return {
        "generatedAtEpochMillis": int(time.time() * 1000),
        "status": health.get("status"),
        "health": health,
        "growth": growth,
        "push": push,
        "ingest": {
            "lastSuccessEpochMillis": ingest.last_success_epoch_ms,
            "lastError": ingest.last_error,
            "feedsOk": ingest.last_feeds_ok,
            "feedsFailed": ingest.last_feeds_failed,
            "published": ingest.published,
            "pendingReview": ingest.pending_review,
            "rawQueuePending": int(raw_pending),
        },
        "providers": {
            "enabledNewsProviders": providers.get("enabledNewsProviders") or [],
            "disabledCount": disabled_count,
            "downCount": down_count,
            "items": providers.get("providers") or [],
        },
        "attention": attention,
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


def get_notification_stats(session: Session) -> dict:
    import os

    fcm_configured = bool(
        os.getenv("FCM_SERVER_KEY", "").strip()
        or os.getenv("FCM_SERVICE_ACCOUNT_FILE", "").strip()
    )
    now = int(time.time() * 1000)
    day_ago = now - 24 * 60 * 60 * 1000
    week_ago = now - 7 * 24 * 60 * 60 * 1000

    total = session.query(func.count(NotificationRow.id)).scalar() or 0
    sent_total = (
        session.query(func.count(NotificationRow.id))
        .filter(NotificationRow.sent.is_(True))
        .scalar()
        or 0
    )
    sent_24h = (
        session.query(func.count(NotificationRow.id))
        .filter(NotificationRow.sent.is_(True))
        .filter(NotificationRow.created_at_epoch_millis >= day_ago)
        .scalar()
        or 0
    )
    sent_7d = (
        session.query(func.count(NotificationRow.id))
        .filter(NotificationRow.sent.is_(True))
        .filter(NotificationRow.created_at_epoch_millis >= week_ago)
        .scalar()
        or 0
    )
    device_total = session.query(func.count(DeviceTokenRow.id)).scalar() or 0
    android_devices = (
        session.query(func.count(DeviceTokenRow.id))
        .filter(DeviceTokenRow.platform == "android")
        .scalar()
        or 0
    )
    latest_token_ms = session.query(
        func.max(DeviceTokenRow.updated_at_epoch_millis)
    ).scalar()
    latest_send_ms = session.query(
        func.max(NotificationRow.created_at_epoch_millis)
    ).scalar()

    return {
        "fcmConfigured": fcm_configured,
        "devicesTotal": int(device_total),
        "androidDevices": int(android_devices),
        "pushesTotal": int(total),
        "pushesSent": int(sent_total),
        "pushesSent24h": int(sent_24h),
        "pushesSent7d": int(sent_7d),
        "latestDeviceTokenEpochMillis": latest_token_ms,
        "latestPushEpochMillis": latest_send_ms,
    }
