"""Ops health, provider status, and system snapshot for the admin panel."""

from __future__ import annotations

import os
import time
from typing import Any, Optional

from sqlalchemy import desc, func
from sqlalchemy.orm import Session

from ingest_status import load_ingest_status
from media_config import (
    PUBLIC_API_BASE_URL,
    article_image_public_url,
    public_api_configured,
)
from models import ApiUsageRow, ArticleRow, RawArticleRow, SourceRow
from notification_service import FCM_ENABLED


def _ms_ago(hours: float = 0, days: float = 0) -> int:
    return int(time.time() * 1000) - int((days * 24 + hours) * 3600 * 1000)


def _check_postgres(session: Session) -> dict[str, Any]:
    try:
        from sqlalchemy import text

        session.execute(text("SELECT 1"))
        count = session.query(func.count(ArticleRow.id)).scalar() or 0
        return {"status": "ok", "articleCount": count}
    except Exception as exc:
        return {"status": "down", "error": str(exc)[:300]}


def _check_redis() -> dict[str, Any]:
    url = os.getenv("REDIS_URL", "redis://redis:6379/0").strip()
    try:
        import redis

        client = redis.from_url(url, socket_connect_timeout=2, socket_timeout=2)
        client.ping()
        return {"status": "ok"}
    except Exception as exc:
        return {"status": "down", "error": str(exc)[:300]}


def _check_celery() -> dict[str, Any]:
    try:
        from celery_app import celery_app

        inspector = celery_app.control.inspect(timeout=2.0)
        ping = inspector.ping() if inspector else None
        if not ping:
            return {"status": "down", "workers": [], "error": "No workers responded"}
        return {"status": "ok", "workers": sorted(ping.keys())}
    except Exception as exc:
        return {"status": "down", "workers": [], "error": str(exc)[:300]}


def get_ops_health(session: Session) -> dict[str, Any]:
    now = int(time.time() * 1000)
    postgres = _check_postgres(session)
    redis_status = _check_redis()
    celery_status = _check_celery()
    ingest = load_ingest_status()

    ingest_age_ms = None
    ingest_status = "unknown"
    if ingest.last_success_epoch_ms:
        ingest_age_ms = max(0, now - ingest.last_success_epoch_ms)
        # Fresh if success within 30 minutes; warn under 2 hours; else stale.
        if ingest_age_ms <= 30 * 60 * 1000:
            ingest_status = "ok"
        elif ingest_age_ms <= 2 * 60 * 60 * 1000:
            ingest_status = "degraded"
        else:
            ingest_status = "down"
    if ingest.last_error and ingest_status == "ok":
        ingest_status = "degraded"

    fcm = {"status": "ok" if FCM_ENABLED else "disabled", "configured": FCM_ENABLED}

    checks = {
        "postgres": postgres,
        "redis": redis_status,
        "celery": celery_status,
        "ingest": {
            "status": ingest_status,
            "lastSuccessEpochMillis": ingest.last_success_epoch_ms,
            "ageMs": ingest_age_ms,
            "lastError": ingest.last_error,
            "feedsOk": ingest.last_feeds_ok,
            "feedsFailed": ingest.last_feeds_failed,
        },
        "fcm": fcm,
        "publicApiBaseUrl": {
            "status": "ok" if public_api_configured() else "degraded",
            "value": PUBLIC_API_BASE_URL or None,
        },
    }

    statuses = [
        item.get("status") for item in checks.values() if isinstance(item, dict)
    ]
    if any(s == "down" for s in statuses):
        overall = "down"
    elif any(s in {"degraded", "disabled", "unknown"} for s in statuses):
        overall = "degraded"
    else:
        overall = "ok"

    return {
        "status": overall,
        "generatedAtEpochMillis": now,
        "checks": checks,
    }


def get_providers_status(session: Session) -> dict[str, Any]:
    now = int(time.time() * 1000)
    cutoff_1h = _ms_ago(hours=1)
    cutoff_24h = _ms_ago(hours=24)

    sources = session.query(SourceRow).all()
    usage_24h = (
        session.query(ApiUsageRow)
        .filter(ApiUsageRow.recorded_at_epoch_millis >= cutoff_24h)
        .all()
    )

    by_provider: dict[str, dict[str, Any]] = {}

    def bucket(name: str) -> dict[str, Any]:
        key = (name or "unknown").lower()
        if key not in by_provider:
            by_provider[key] = {
                "provider": key,
                "enabled": False,
                "sourceCount": 0,
                "errorCount": 0,
                "autoDisabled": False,
                "success1h": 0,
                "fail1h": 0,
                "success24h": 0,
                "fail24h": 0,
                "lastSuccessEpochMillis": None,
                "lastFailureEpochMillis": None,
                "lastError": None,
                "keyConfigured": False,
            }
        return by_provider[key]

    key_env = {
        "newsdata": "NEWSDATA_API_KEY",
        "gnews": "GNEWS_API_KEY",
        "currents": "CURRENTS_API_KEY",
        "mediastack": "MEDIASTACK_API_KEY",
        "newsapi": "NEWSAPI_API_KEY",
        "thenewsapi": "THENEWSAPI_API_KEY",
        "guardian": "GUARDIAN_API_KEY",
        "nyt": "NYT_API_KEY",
        "gdelt": None,
        "bingnews": "BING_NEWS_API_KEY",
        "rss": None,
    }

    for source in sources:
        name = (source.provider_name or source.source_type or "unknown").lower()
        item = bucket(name)
        item["sourceCount"] += 1
        if source.enabled:
            item["enabled"] = True
        item["errorCount"] = max(item["errorCount"], source.error_count or 0)
        if (source.error_count or 0) >= 10 and not source.enabled:
            item["autoDisabled"] = True
        if source.last_success_at_epoch_millis:
            prev = item["lastSuccessEpochMillis"] or 0
            item["lastSuccessEpochMillis"] = max(
                prev, source.last_success_at_epoch_millis
            )
        if source.last_error_at_epoch_millis:
            prev = item["lastFailureEpochMillis"] or 0
            if source.last_error_at_epoch_millis >= prev:
                item["lastFailureEpochMillis"] = source.last_error_at_epoch_millis

    for row in usage_24h:
        item = bucket(row.provider)
        if row.success:
            item["success24h"] += 1
            if row.recorded_at_epoch_millis >= cutoff_1h:
                item["success1h"] += 1
            prev = item["lastSuccessEpochMillis"] or 0
            item["lastSuccessEpochMillis"] = max(prev, row.recorded_at_epoch_millis)
        else:
            item["fail24h"] += 1
            if row.recorded_at_epoch_millis >= cutoff_1h:
                item["fail1h"] += 1
            prev = item["lastFailureEpochMillis"] or 0
            if row.recorded_at_epoch_millis >= prev:
                item["lastFailureEpochMillis"] = row.recorded_at_epoch_millis
                item["lastError"] = row.error_message

    enabled_raw = os.getenv("ENABLED_NEWS_PROVIDERS", "rss")
    enabled_set = {p.strip().lower() for p in enabled_raw.split(",") if p.strip()}

    providers = []
    for key, item in sorted(by_provider.items()):
        env_name = key_env.get(key)
        if env_name is None and key in {"rss", "gdelt"}:
            item["keyConfigured"] = True
        elif env_name:
            item["keyConfigured"] = bool(os.getenv(env_name, "").strip())
        else:
            item["keyConfigured"] = False
        total_24 = item["success24h"] + item["fail24h"]
        item["successRate24h"] = (
            round(100.0 * item["success24h"] / total_24, 1) if total_24 else None
        )
        item["inEnabledList"] = key in enabled_set or (
            key == "rss" and "rss" in enabled_set
        )
        if item["fail1h"] >= 3 and item["success1h"] == 0:
            item["status"] = "down"
        elif item["fail24h"] > item["success24h"] and item["fail24h"] >= 3:
            item["status"] = "degraded"
        elif item["autoDisabled"] and not item["enabled"]:
            item["status"] = "down"
        elif item["enabled"] or item["inEnabledList"]:
            item["status"] = "ok" if total_24 > 0 else "unknown"
        else:
            item["status"] = "disabled"
        providers.append(item)

    return {
        "generatedAtEpochMillis": now,
        "enabledNewsProviders": sorted(enabled_set),
        "providers": providers,
    }


def list_provider_failures(
    session: Session,
    *,
    provider: str = "",
    limit: int = 50,
) -> dict[str, Any]:
    query = session.query(ApiUsageRow).filter(ApiUsageRow.success.is_(False))
    if provider.strip():
        query = query.filter(ApiUsageRow.provider == provider.strip().lower())
    rows = query.order_by(desc(ApiUsageRow.recorded_at_epoch_millis)).limit(limit).all()
    return {
        "failures": [
            {
                "provider": row.provider,
                "sourceId": row.source_id,
                "errorMessage": row.error_message,
                "latencyMs": row.latency_ms,
                "recordedAtEpochMillis": row.recorded_at_epoch_millis,
            }
            for row in rows
        ]
    }


def get_system_snapshot(session: Session) -> dict[str, Any]:
    raw_pending = (
        session.query(func.count(RawArticleRow.id))
        .filter(RawArticleRow.processed.is_(False))
        .scalar()
        or 0
    )
    ingest = load_ingest_status()
    return {
        "generatedAtEpochMillis": int(time.time() * 1000),
        "flags": {
            "useCeleryIngest": os.getenv("USE_CELERY_INGEST", "true").lower()
            in {"1", "true", "yes"},
            "publicApiBaseUrl": PUBLIC_API_BASE_URL or None,
            "requireApiKey": os.getenv("REQUIRE_API_KEY", "false").lower()
            in {"1", "true", "yes"},
            "apiKeyConfigured": bool(os.getenv("API_KEY", "").strip()),
            "fcmConfigured": FCM_ENABLED,
            "enabledNewsProviders": os.getenv("ENABLED_NEWS_PROVIDERS", "rss"),
            "videoAutoplayEnabled": os.getenv("VIDEO_AUTOPLAY_ENABLED", "true"),
        },
        "queues": {
            "rawArticlesPending": raw_pending,
        },
        "ingest": {
            "lastSuccessEpochMillis": ingest.last_success_epoch_ms,
            "lastError": ingest.last_error,
            "providerFetchCounts": ingest.provider_fetch_counts,
        },
    }


def article_admin_image_url(row: ArticleRow) -> Optional[str]:
    """Hosted image URL when configured; otherwise original publisher URL."""
    if not row.image_url and not getattr(row, "thumbnail_url", None):
        return None
    if public_api_configured():
        return article_image_public_url(row.id, width=480)
    return getattr(row, "thumbnail_url", None) or row.image_url
