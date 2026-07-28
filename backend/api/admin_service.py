"""Read models and aggregations for the admin dashboard."""

from __future__ import annotations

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
    from ads_gate import ads_enabled, compute_retention

    retention = compute_retention(session)
    ads = ads_enabled(session)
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
            "openRate7d": push.get("openRate7d"),
            "opens7d": push.get("opens7d"),
            "abStats7d": push.get("abStats7d") or {},
            "quietHoursActive": push.get("quietHoursActive"),
            "sendAllowed": push.get("sendAllowed"),
        },
        "growth": {
            "newDevices24h": growth["newDevices24h"],
            "newDevices7d": growth["newDevices7d"],
            "dau": growth["dau"],
            "wau": growth["wau"],
        },
        "retention": retention,
        "ads": {
            "enabled": ads["enabled"],
            "d7Retention": ads["d7Retention"],
            "threshold": ads["threshold"],
            "meetsThreshold": ads["meetsThreshold"],
            "adImpressions7d": ads.get("adImpressions7d"),
            "adClicks7d": ads.get("adClicks7d"),
            "adCtr7d": ads.get("adCtr7d"),
        },
        "series14d": _daily_series(session, days=14),
        "impressions": _impression_aggregates(session),
        "mindFuel": _mind_fuel_metrics(session),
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
    learned = []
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
        learned_count = (
            session.query(func.count(UserEventRow.id))
            .filter(UserEventRow.event_type == "learned")
            .filter(
                UserEventRow.recorded_at_epoch_millis >= start,
                UserEventRow.recorded_at_epoch_millis < end,
            )
            .scalar()
            or 0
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
        learned.append({"day": label, "count": int(learned_count)})
    return {
        "newDevices": new_devices,
        "dau": dau_series,
        "impressions": impressions,
        "learned": learned,
    }


# Rough category keyword buckets for Mind Fuel lane depth (published cards / day).
_LANE_CATEGORY_KEYWORDS = {
    "exam": (
        "exam",
        "current affairs",
        "education",
        "upsc",
        "government",
        "policy",
        "scheme",
    ),
    "ai": (
        "artificial intelligence",
        "ai ",
        " machine learning",
        "openai",
        "anthropic",
        "technology",
        "developer",
        "programming",
        "nvidia",
        "google",
        "meta",
    ),
    "civic": (
        "science",
        "finance",
        "civic",
        "curiosity",
        "climate",
        "health",
        "environment",
    ),
}


def _lane_for_category(category: str) -> str | None:
    text = f" {(category or '').lower()} "
    for lane, keywords in _LANE_CATEGORY_KEYWORDS.items():
        for keyword in keywords:
            if keyword in text or text.strip() == keyword.strip():
                return lane
    # Loose contains for short labels like "AI"
    lowered = (category or "").lower()
    if "ai" in lowered or "tech" in lowered:
        return "ai"
    if "exam" in lowered or "affairs" in lowered or "education" in lowered:
        return "exam"
    if "civic" in lowered or "science" in lowered:
        return "civic"
    return None


def _mind_fuel_metrics(session: Session) -> dict:
    """Push → open → learned funnel, lane depth, share rate, learned retention."""
    day_ago = _ms(hours=24)
    week_ago = _ms(days=7)

    learned_24h = (
        session.query(func.count(UserEventRow.id))
        .filter(UserEventRow.event_type == "learned")
        .filter(UserEventRow.recorded_at_epoch_millis >= day_ago)
        .scalar()
        or 0
    )
    learned_7d = (
        session.query(func.count(UserEventRow.id))
        .filter(UserEventRow.event_type == "learned")
        .filter(UserEventRow.recorded_at_epoch_millis >= week_ago)
        .scalar()
        or 0
    )
    share_7d = (
        session.query(func.count(UserEventRow.id))
        .filter(UserEventRow.event_type == "share")
        .filter(UserEventRow.recorded_at_epoch_millis >= week_ago)
        .scalar()
        or 0
    )
    share_per_100_learned = None
    if learned_7d > 0:
        share_per_100_learned = round(100.0 * float(share_7d) / float(learned_7d), 2)

    push_open_devices = {
        row[0]
        for row in session.query(UserEventRow.device_id)
        .filter(UserEventRow.event_type == "push_open")
        .filter(UserEventRow.recorded_at_epoch_millis >= day_ago)
        .distinct()
        .all()
        if row[0]
    }
    learned_after_push = 0
    if push_open_devices:
        learned_after_push = (
            session.query(func.count(func.distinct(UserEventRow.device_id)))
            .filter(UserEventRow.device_id.in_(list(push_open_devices)))
            .filter(UserEventRow.event_type == "learned")
            .filter(UserEventRow.recorded_at_epoch_millis >= day_ago)
            .scalar()
            or 0
        )
    funnel = {
        "pushOpensDevices24h": len(push_open_devices),
        "learnedAfterPushDevices24h": int(learned_after_push),
        "conversionRate": (
            round(float(learned_after_push) / float(len(push_open_devices)), 4)
            if push_open_devices
            else None
        ),
    }

    # Lane depth: distinct published articles in last 24h per Mind Fuel lane.
    published_rows = (
        session.query(ArticleRow.category, ArticleRow.id)
        .filter(ArticleRow.publish_status == "published")
        .filter(ArticleRow.published_at_epoch_millis >= day_ago)
        .all()
    )
    lane_ids: dict[str, set[str]] = {"exam": set(), "ai": set(), "civic": set()}
    for category, article_id in published_rows:
        lane = _lane_for_category(category or "")
        if lane and article_id:
            lane_ids[lane].add(article_id)
    lane_depth = {
        lane: {
            "distinctCards24h": len(ids),
            "target": 20,
            "meetsTarget": len(ids) >= 20,
        }
        for lane, ids in lane_ids.items()
    }

    # Learned-preferring D1/D7 (subset of retention using learned events only).
    from ads_gate import compute_retention

    retention = compute_retention(session)
    now = int(time.time() * 1000)
    created = _device_created_col()

    def _learned_cohort(start_offset_days: int, end_offset_days: int, return_after_days: int):
        cohort_start = now - end_offset_days * 86_400_000
        cohort_end = now - start_offset_days * 86_400_000
        return_after = now - (end_offset_days - return_after_days) * 86_400_000
        device_ids = [
            row[0]
            for row in session.query(DeviceTokenRow.device_id)
            .filter(created >= cohort_start, created < cohort_end)
            .all()
        ]
        cohort_size = len(device_ids)
        if cohort_size == 0:
            return {"cohortSize": 0, "returned": 0, "rate": None}
        returned = (
            session.query(func.count(func.distinct(UserEventRow.device_id)))
            .filter(UserEventRow.device_id.in_(device_ids))
            .filter(UserEventRow.recorded_at_epoch_millis >= return_after)
            .filter(UserEventRow.event_type == "learned")
            .scalar()
            or 0
        )
        return {
            "cohortSize": cohort_size,
            "returned": int(returned),
            "rate": round(returned / cohort_size, 4),
        }

    # Image vs text push open rates (7d).
    image_sent = (
        session.query(func.count(NotificationRow.id))
        .filter(NotificationRow.sent.is_(True))
        .filter(NotificationRow.created_at_epoch_millis >= week_ago)
        .filter(NotificationRow.image_url.isnot(None))
        .filter(NotificationRow.image_url != "")
        .scalar()
        or 0
    )
    image_opens = (
        session.query(func.coalesce(func.sum(NotificationRow.open_count), 0))
        .filter(NotificationRow.sent.is_(True))
        .filter(NotificationRow.created_at_epoch_millis >= week_ago)
        .filter(NotificationRow.image_url.isnot(None))
        .filter(NotificationRow.image_url != "")
        .scalar()
        or 0
    )
    text_sent = (
        session.query(func.count(NotificationRow.id))
        .filter(NotificationRow.sent.is_(True))
        .filter(NotificationRow.created_at_epoch_millis >= week_ago)
        .filter(
            or_(
                NotificationRow.image_url.is_(None),
                NotificationRow.image_url == "",
            )
        )
        .scalar()
        or 0
    )
    text_opens = (
        session.query(func.coalesce(func.sum(NotificationRow.open_count), 0))
        .filter(NotificationRow.sent.is_(True))
        .filter(NotificationRow.created_at_epoch_millis >= week_ago)
        .filter(
            or_(
                NotificationRow.image_url.is_(None),
                NotificationRow.image_url == "",
            )
        )
        .scalar()
        or 0
    )

    return {
        "learned24h": int(learned_24h),
        "learned7d": int(learned_7d),
        "share7d": int(share_7d),
        "sharePer100Learned": share_per_100_learned,
        "funnel24h": funnel,
        "laneDepth24h": lane_depth,
        "learnedRetention": {
            "d1": _learned_cohort(1, 2, 1),
            "d7": _learned_cohort(7, 8, 7),
        },
        "engagementRetention": retention,
        "pushImageVsText7d": {
            "withImage": {
                "sent": int(image_sent),
                "opens": int(image_opens),
                "openRate": (
                    round(float(image_opens) / float(image_sent), 4)
                    if image_sent
                    else None
                ),
            },
            "textOnly": {
                "sent": int(text_sent),
                "opens": int(text_opens),
                "openRate": (
                    round(float(text_opens) / float(text_sent), 4) if text_sent else None
                ),
            },
        },
    }


def list_admin_actions(session: Session, limit: int = 100) -> list[dict]:
    rows = (
        session.query(AdminActionRow)
        .order_by(desc(AdminActionRow.recorded_at_epoch_millis))
        .limit(limit)
        .all()
    )
    article_ids = {row.article_id for row in rows if row.article_id and row.article_id != "system"}
    headlines: dict = {}
    if article_ids:
        headlines = dict(
            session.query(ArticleRow.id, ArticleRow.headline)
            .filter(ArticleRow.id.in_(article_ids))
            .all()
        )
    return [
        {
            "id": row.id,
            "articleId": row.article_id,
            "headline": headlines.get(row.article_id),
            "action": row.action,
            "actor": row.actor,
            "note": row.note,
            "recordedAtEpochMillis": row.recorded_at_epoch_millis,
        }
        for row in rows
    ]


def _editorial_pulse(session: Session) -> dict:
    """Compact editorial snapshot for Cockpit (from dashboard stats)."""
    status_counts = dict(
        session.query(ArticleRow.publish_status, func.count(ArticleRow.id))
        .group_by(ArticleRow.publish_status)
        .all()
    )
    recent_articles = (
        session.query(ArticleRow)
        .order_by(desc(ArticleRow.published_at_epoch_millis))
        .limit(6)
        .all()
    )
    recent_actions = list_admin_actions(session, limit=8)
    return {
        "articles": {
            "published": status_counts.get("published", 0),
            "pendingReview": status_counts.get("pending_review", 0),
            "rejected": status_counts.get("rejected", 0),
        },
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
        "recentActions": recent_actions,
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
        "editorial": _editorial_pulse(session),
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
            "imageUrl": getattr(row, "image_url", None) or None,
            "sent": row.sent,
            "createdAtEpochMillis": row.created_at_epoch_millis,
            "topic": getattr(row, "topic", None) or "breaking",
            "lane": getattr(row, "lane", None) or "",
            "variant": getattr(row, "variant", None) or "",
            "openCount": int(getattr(row, "open_count", 0) or 0),
        }
        for row in rows
    ]


def get_notification_stats(session: Session) -> dict:
    import os

    from notification_service import (
        NOTIFICATION_MAX_PER_DAY,
        check_send_allowed,
        is_quiet_hours,
        pushes_sent_today,
    )
    from notification_templates import list_lane_templates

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
    opens_7d = (
        session.query(func.coalesce(func.sum(NotificationRow.open_count), 0))
        .filter(NotificationRow.created_at_epoch_millis >= week_ago)
        .scalar()
        or 0
    )
    opens_total = (
        session.query(func.coalesce(func.sum(NotificationRow.open_count), 0)).scalar()
        or 0
    )
    push_open_events_7d = (
        session.query(func.count(UserEventRow.id))
        .filter(UserEventRow.event_type == "push_open")
        .filter(UserEventRow.recorded_at_epoch_millis >= week_ago)
        .scalar()
        or 0
    )
    open_rate_7d = None
    if sent_7d > 0:
        open_rate_7d = round(float(opens_7d) / float(sent_7d), 4)

    # A/B open rates for last 7d
    ab_rows = (
        session.query(
            NotificationRow.variant,
            func.count(NotificationRow.id),
            func.coalesce(func.sum(NotificationRow.open_count), 0),
        )
        .filter(NotificationRow.sent.is_(True))
        .filter(NotificationRow.created_at_epoch_millis >= week_ago)
        .filter(NotificationRow.variant.in_(["a", "b"]))
        .group_by(NotificationRow.variant)
        .all()
    )
    ab_stats = {}
    for variant, count, opens in ab_rows:
        ab_stats[variant] = {
            "sent": int(count),
            "opens": int(opens),
            "openRate": round(float(opens) / float(count), 4) if count else None,
        }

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
    allowed, block_reason = check_send_allowed(session)

    digest = {}
    try:
        from push_digest_service import schedule_status

        digest = schedule_status(session)
    except Exception:
        digest = {}

    return {
        "fcmConfigured": fcm_configured,
        "devicesTotal": int(device_total),
        "androidDevices": int(android_devices),
        "pushesTotal": int(total),
        "pushesSent": int(sent_total),
        "pushesSent24h": int(sent_24h),
        "pushesSent7d": int(sent_7d),
        "pushesSentToday": int(pushes_sent_today(session)),
        "maxPerDay": NOTIFICATION_MAX_PER_DAY,
        "quietHoursActive": is_quiet_hours(),
        "sendAllowed": allowed,
        "sendBlockReason": block_reason or None,
        "opens7d": int(opens_7d),
        "opensTotal": int(opens_total),
        "pushOpenEvents7d": int(push_open_events_7d),
        "openRate7d": open_rate_7d,
        "abStats7d": ab_stats,
        "lanes": list_lane_templates(),
        "latestDeviceTokenEpochMillis": latest_token_ms,
        "latestPushEpochMillis": latest_send_ms,
        "digest": {
            "enabled": digest.get("enabled"),
            "mode": digest.get("mode"),
            "pushesPerDay": digest.get("pushesPerDay"),
            "intervalMinutes": digest.get("intervalMinutes"),
            "digestsSentToday": digest.get("digestsSentToday"),
            "nextDue": digest.get("nextDue"),
        },
    }
