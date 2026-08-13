"""Scheduled push digests: fixed IST slots or repeating interval (e.g. every 30 min)."""

from __future__ import annotations

import json
import logging
import re
from datetime import datetime, timedelta, timezone
from typing import Any, Optional

from sqlalchemy import desc, or_
from sqlalchemy.orm import Session

from models import AppSettingRow, ArticleRow, NotificationRow, now_ms
from notification_service import (
    DIGEST_COLLAPSE_KEY,
    check_send_allowed,
    queue_notification,
    resolve_push_image_url,
    send_fcm_prefer_devices,
)
from notification_templates import LANE_DEFINITIONS, format_toi_push_copy

logger = logging.getLogger("trusted_news.push_digest")

SETTING_KEY = "push_digest"
_IST = timezone(timedelta(hours=5, minutes=30))
_TIME_RE = re.compile(r"^([01]?\d|2[0-3]):([0-5]\d)(?::[0-5]\d)?$")
_WINDOW_MINUTES = 5
_INTERVAL_LANES = ("exam", "ai", "civic", "breaking")

DEFAULT_TIME_TEMPLATE = [
    ("09:00", "Morning brief", "exam"),
    ("13:00", "Afternoon brief", "ai"),
    ("19:00", "Evening brief", "civic"),
    ("11:00", "Midday brief", "exam"),
    ("16:00", "Late afternoon brief", "ai"),
    ("20:00", "Night brief", "civic"),
]


def _ist_now() -> datetime:
    return datetime.now(_IST)


def _ist_today_str(now: datetime | None = None) -> str:
    return (now or _ist_now()).strftime("%Y-%m-%d")


def _default_slots(count: int) -> list[dict[str, str]]:
    n = max(1, min(6, int(count)))
    slots: list[dict[str, str]] = []
    for i in range(n):
        time_ist, heading, lane = DEFAULT_TIME_TEMPLATE[i]
        slots.append(
            {
                "id": f"s{i + 1}",
                "timeIst": time_ist,
                "heading": heading,
                "lane": lane,
            }
        )
    return slots


def default_push_digest_settings() -> dict[str, Any]:
    return {
        "enabled": True,
        "mode": "interval",
        "intervalMinutes": 30,
        "intervalHeading": "",
        "intervalLane": "rotate",
        "lastIntervalSentEpochMillis": 0,
        "pushesPerDay": 3,
        "slots": _default_slots(3),
    }


def _parse_time_ist(value: str) -> tuple[int, int] | None:
    match = _TIME_RE.match((value or "").strip())
    if not match:
        return None
    return int(match.group(1)), int(match.group(2))


def _normalize_mode(raw: dict[str, Any]) -> str:
    mode = str(raw.get("mode") or "").strip().lower()
    if mode in {"interval", "slots"}:
        return mode
    # Legacy rows saved before interval mode existed.
    if isinstance(raw.get("slots"), list) and raw.get("slots"):
        return "slots"
    return "interval"


def normalize_push_digest_settings(raw: dict[str, Any] | None) -> dict[str, Any]:
    base = default_push_digest_settings()
    if not isinstance(raw, dict):
        return base

    enabled = bool(raw.get("enabled", True))
    mode = _normalize_mode(raw)

    try:
        interval_minutes = int(raw.get("intervalMinutes") or base["intervalMinutes"])
    except (TypeError, ValueError):
        interval_minutes = int(base["intervalMinutes"])
    interval_minutes = max(15, min(120, interval_minutes))

    # Empty heading = push title is just the article headline (no brand prefix).
    if "intervalHeading" in raw:
        interval_heading = str(raw.get("intervalHeading") or "").strip()
    else:
        interval_heading = str(base["intervalHeading"] or "").strip()

    interval_lane = str(raw.get("intervalLane") or "rotate").strip().lower()
    if interval_lane not in LANE_DEFINITIONS and interval_lane != "rotate":
        interval_lane = "rotate"

    try:
        last_interval_sent = int(raw.get("lastIntervalSentEpochMillis") or 0)
    except (TypeError, ValueError):
        last_interval_sent = 0

    try:
        pushes = int(raw.get("pushesPerDay") or 3)
    except (TypeError, ValueError):
        pushes = 3
    pushes = max(1, min(6, pushes))

    incoming = raw.get("slots")
    slots: list[dict[str, str]] = []
    if isinstance(incoming, list):
        for idx, item in enumerate(incoming):
            if not isinstance(item, dict):
                continue
            time_ist = str(item.get("timeIst") or "").strip()
            parsed = _parse_time_ist(time_ist)
            if parsed is None:
                continue
            heading = str(item.get("heading") or "").strip() or f"Brief {idx + 1}"
            lane = str(item.get("lane") or "breaking").strip().lower()
            if lane not in LANE_DEFINITIONS:
                lane = "breaking"
            slot_id = str(item.get("id") or f"s{idx + 1}").strip() or f"s{idx + 1}"
            slots.append(
                {
                    "id": slot_id[:32],
                    "timeIst": f"{parsed[0]:02d}:{parsed[1]:02d}",
                    "heading": heading[:80],
                    "lane": lane,
                }
            )

    if len(slots) != pushes:
        resized = slots[:pushes]
        while len(resized) < pushes:
            i = len(resized)
            time_ist, heading, lane = DEFAULT_TIME_TEMPLATE[i]
            resized.append(
                {
                    "id": f"s{i + 1}",
                    "timeIst": time_ist,
                    "heading": heading,
                    "lane": lane,
                }
            )
        slots = resized

    return {
        "enabled": enabled,
        "mode": mode,
        "intervalMinutes": interval_minutes,
        "intervalHeading": interval_heading[:80],
        "intervalLane": interval_lane,
        "lastIntervalSentEpochMillis": max(0, last_interval_sent),
        "pushesPerDay": pushes,
        "slots": slots,
    }


def get_push_digest_settings(session: Session) -> dict[str, Any]:
    row = session.get(AppSettingRow, SETTING_KEY)
    if row is None or not (row.value_json or "").strip():
        return default_push_digest_settings()
    try:
        raw = json.loads(row.value_json)
    except json.JSONDecodeError:
        return default_push_digest_settings()
    return normalize_push_digest_settings(raw)


def save_push_digest_settings(session: Session, payload: dict[str, Any]) -> dict[str, Any]:
    existing = get_push_digest_settings(session)
    merged = {**existing, **(payload or {})}
    if "lastIntervalSentEpochMillis" not in (payload or {}):
        merged["lastIntervalSentEpochMillis"] = existing.get(
            "lastIntervalSentEpochMillis", 0
        )
    normalized = normalize_push_digest_settings(merged)
    row = session.get(AppSettingRow, SETTING_KEY)
    blob = json.dumps(normalized, ensure_ascii=False)
    if row is None:
        row = AppSettingRow(
            key=SETTING_KEY,
            value_json=blob,
            updated_at_epoch_millis=now_ms(),
        )
        session.add(row)
    else:
        row.value_json = blob
        row.updated_at_epoch_millis = now_ms()
    session.commit()
    return normalized


def _persist_last_interval_sent(session: Session, sent_at_ms: int) -> None:
    settings = get_push_digest_settings(session)
    settings["lastIntervalSentEpochMillis"] = sent_at_ms
    row = session.get(AppSettingRow, SETTING_KEY)
    blob = json.dumps(settings, ensure_ascii=False)
    if row is None:
        row = AppSettingRow(
            key=SETTING_KEY,
            value_json=blob,
            updated_at_epoch_millis=now_ms(),
        )
        session.add(row)
    else:
        row.value_json = blob
        row.updated_at_epoch_millis = now_ms()
    session.commit()


def _digest_variant(slot_id: str, day: str) -> str:
    return f"digest:{slot_id}:{day}"


def _interval_variant(day: str, bucket: int) -> str:
    return f"digest:interval:{day}:{bucket}"


def slot_sent_today(session: Session, slot_id: str, day: str | None = None) -> bool:
    day = day or _ist_today_str()
    variant = _digest_variant(slot_id, day)
    found = (
        session.query(NotificationRow.id)
        .filter(NotificationRow.variant == variant)
        .filter(NotificationRow.sent.is_(True))
        .first()
    )
    return found is not None


def interval_bucket(now: datetime, interval_minutes: int) -> int:
    minutes_since_midnight = now.hour * 60 + now.minute
    return minutes_since_midnight // max(1, interval_minutes)


def interval_sent_for_bucket(
    session: Session,
    *,
    day: str,
    bucket: int,
) -> bool:
    """True if this interval bucket is already claimed (queued or sent).

    Any row with the variant counts — not only sent=True — so two Celery
    workers cannot both pass the check while the first is still sending.
    """
    variant = _interval_variant(day, bucket)
    found = (
        session.query(NotificationRow.id)
        .filter(NotificationRow.variant == variant)
        .first()
    )
    return found is not None


def digests_sent_today(session: Session, day: str | None = None) -> int:
    day = day or _ist_today_str()
    return (
        session.query(NotificationRow.id)
        .filter(NotificationRow.variant.like(f"digest:%:{day}%"))
        .filter(NotificationRow.sent.is_(True))
        .count()
    )


def _lane_for_interval(settings: dict[str, Any], session: Session) -> str:
    configured = str(settings.get("intervalLane") or "rotate").lower()
    if configured in LANE_DEFINITIONS:
        return configured
    sent_today = digests_sent_today(session)
    return _INTERVAL_LANES[sent_today % len(_INTERVAL_LANES)]


def _pushed_article_ids(
    session: Session,
    *,
    since_ms: int | None = None,
) -> set[str]:
    query = (
        session.query(NotificationRow.article_id)
        .filter(NotificationRow.sent.is_(True))
        .filter(NotificationRow.article_id.isnot(None))
    )
    if since_ms is not None:
        query = query.filter(NotificationRow.created_at_epoch_millis >= since_ms)
    return {row[0] for row in query.all() if row[0]}


def pick_digest_article(
    session: Session,
    *,
    min_reuse_minutes: int = 12 * 60,
    require_unpushed: bool = False,
) -> Optional[ArticleRow]:
    """Pick a published story with a hero image for push.

    Interval mode sets require_unpushed=True so the same article is never
    re-sent. Slot mode only avoids recent repeats, with a soft fallback.
    """
    cutoff_age = now_ms() - 48 * 60 * 60 * 1000
    if require_unpushed:
        # Never re-send an article that was already pushed (last 14 days).
        pushed = _pushed_article_ids(
            session,
            since_ms=now_ms() - 14 * 24 * 60 * 60 * 1000,
        )
    else:
        recent_push_cutoff = now_ms() - max(15, min_reuse_minutes) * 60 * 1000
        pushed = _pushed_article_ids(session, since_ms=recent_push_cutoff)

    candidates = (
        session.query(ArticleRow)
        .filter(ArticleRow.publish_status == "published")
        .filter(ArticleRow.published_at_epoch_millis >= cutoff_age)
        .filter(
            or_(
                (ArticleRow.hosted_image_url.isnot(None) & (ArticleRow.hosted_image_url != "")),
                (ArticleRow.image_url.isnot(None) & (ArticleRow.image_url != "")),
            )
        )
        .order_by(
            desc(ArticleRow.published_at_epoch_millis),
            desc(ArticleRow.rank_score),
        )
        .limit(200)
        .all()
    )
    for article in candidates:
        if article.id in pushed:
            continue
        return article

    if require_unpushed:
        # Prefer skipping the slot over spamming the same story.
        return None

    return (
        session.query(ArticleRow)
        .filter(ArticleRow.publish_status == "published")
        .filter(
            or_(
                (ArticleRow.hosted_image_url.isnot(None) & (ArticleRow.hosted_image_url != "")),
                (ArticleRow.image_url.isnot(None) & (ArticleRow.image_url != "")),
            )
        )
        .order_by(desc(ArticleRow.published_at_epoch_millis))
        .first()
    )


def _slot_due(slot: dict[str, str], now: datetime) -> bool:
    parsed = _parse_time_ist(slot.get("timeIst") or "")
    if parsed is None:
        return False
    hour, minute = parsed
    slot_dt = now.replace(hour=hour, minute=minute, second=0, microsecond=0)
    if now < slot_dt:
        return False
    delta = (now - slot_dt).total_seconds()
    return 0 <= delta < _WINDOW_MINUTES * 60


def _interval_due(settings: dict[str, Any], now: datetime) -> bool:
    interval_minutes = int(settings.get("intervalMinutes") or 30)
    last_sent = int(settings.get("lastIntervalSentEpochMillis") or 0)
    if last_sent <= 0:
        return True
    elapsed_ms = now_ms() - last_sent
    return elapsed_ms >= interval_minutes * 60 * 1000


def _send_digest(
    session: Session,
    *,
    heading: str,
    lane: str,
    variant: str,
    min_reuse_minutes: int,
    skip_daily_cap: bool,
    skip_quiet_hours: bool,
    force: bool,
    slot_id: str | None = None,
    require_unpushed: bool = False,
) -> dict[str, Any]:
    if not force:
        allowed, reason = check_send_allowed(
            session,
            skip_daily_cap=skip_daily_cap,
            skip_quiet_hours=skip_quiet_hours,
        )
        if not allowed:
            return {
                "sent": False,
                "reason": reason,
                "slotId": slot_id,
            }

    article = pick_digest_article(
        session,
        min_reuse_minutes=min_reuse_minutes,
        require_unpushed=require_unpushed,
    )
    if article is None:
        return {
            "sent": False,
            "reason": "no_new_article" if require_unpushed else "no_article",
            "slotId": slot_id,
        }

    if lane not in LANE_DEFINITIONS:
        lane = "breaking"
    topic = LANE_DEFINITIONS[lane]["topic"]

    headline = article.headline or "Today’s brief"
    heading = (heading or "").strip()
    why = (getattr(article, "why_it_matters", None) or "").strip()
    summary = (article.summary or "").strip()
    # Optional interval heading prefixes the TOI hook without burning the whole title budget.
    source_headline = f"{heading}: {headline}" if heading else headline
    toi = format_toi_push_copy(source_headline, summary=summary, why=why)
    title = toi["title"]
    body = toi["body"]

    image_url = resolve_push_image_url(session, article=article)
    row = queue_notification(
        session,
        title=title,
        body=body,
        article_id=article.id,
        image_url=image_url,
        topic=topic,
        lane=lane,
        variant=variant,
    )
    if variant:
        first = (
            session.query(NotificationRow.id)
            .filter(NotificationRow.variant == variant)
            .order_by(NotificationRow.id.asc())
            .first()
        )
        claimed_id = first[0] if first else row.id
        if claimed_id != row.id:
            logger.info("Digest variant already claimed variant=%s", variant)
            return {
                "sent": False,
                "reason": "already_sent",
                "slotId": slot_id,
                "notificationId": row.id,
                "articleId": article.id,
            }
    fcm_data: dict[str, str] = {
        "notificationId": str(row.id),
        "articleId": article.id,
        "lane": lane,
        "variant": variant,
        "collapseKey": DIGEST_COLLAPSE_KEY,
    }
    if image_url:
        fcm_data["imageUrl"] = image_url

    topic_sent, device_sent = send_fcm_prefer_devices(
        session, topic, title, body, fcm_data
    )
    sent = bool(topic_sent or device_sent > 0)
    sent_at = now_ms()
    if sent:
        row.sent = True
        session.commit()
        logger.info(
            "Digest sent variant=%s article=%s image=%s devices=%s",
            variant,
            article.id,
            bool(image_url),
            device_sent,
        )
    else:
        session.commit()
        logger.warning("Digest queued but FCM inactive variant=%s", variant)

    return {
        "sent": sent,
        "slotId": slot_id,
        "notificationId": row.id,
        "articleId": article.id,
        "title": title,
        "imageUrl": image_url,
        "topicSent": bool(topic_sent),
        "deviceSent": int(device_sent),
        "reason": None if sent else "fcm_disabled",
        "sentAtEpochMillis": sent_at if sent else None,
    }


def send_digest_for_slot(
    session: Session,
    slot: dict[str, str],
    *,
    force: bool = False,
) -> dict[str, Any]:
    """Send one digest for a fixed IST slot."""
    day = _ist_today_str()
    slot_id = slot.get("id") or "s1"
    if not force and slot_sent_today(session, slot_id, day):
        return {"sent": False, "reason": "already_sent", "slotId": slot_id}

    heading = (slot.get("heading") or "").strip()
    lane = (slot.get("lane") or "breaking").strip().lower()
    variant = _digest_variant(slot_id, day)
    result = _send_digest(
        session,
        heading=heading,
        lane=lane,
        variant=variant,
        min_reuse_minutes=12 * 60,
        skip_daily_cap=False,
        skip_quiet_hours=False,
        force=force,
        slot_id=slot_id,
    )
    return result


def send_interval_digest(
    session: Session,
    settings: dict[str, Any] | None = None,
    *,
    force: bool = False,
) -> dict[str, Any]:
    """Send one interval digest to all registered devices + lane topic."""
    settings = settings or get_push_digest_settings(session)
    now = _ist_now()
    day = _ist_today_str(now)
    interval_minutes = int(settings.get("intervalMinutes") or 30)
    bucket = interval_bucket(now, interval_minutes)

    if not force and interval_sent_for_bucket(session, day=day, bucket=bucket):
        return {
            "sent": False,
            "reason": "already_sent",
            "mode": "interval",
            "bucket": bucket,
        }

    if not force and not _interval_due(settings, now):
        return {
            "sent": False,
            "reason": "not_due",
            "mode": "interval",
            "bucket": bucket,
        }

    heading = str(settings.get("intervalHeading") or "").strip()
    lane = _lane_for_interval(settings, session)
    variant = _interval_variant(day, bucket)
    result = _send_digest(
        session,
        heading=heading,
        lane=lane,
        variant=variant,
        min_reuse_minutes=max(15, interval_minutes - 5),
        skip_daily_cap=False,
        skip_quiet_hours=False,
        force=force,
        slot_id=None,
        require_unpushed=True,
    )
    result["mode"] = "interval"
    result["bucket"] = bucket
    result["intervalMinutes"] = interval_minutes
    result["lane"] = lane

    if result.get("sent"):
        _persist_last_interval_sent(session, int(result.get("sentAtEpochMillis") or now_ms()))
    return result


def run_due_digests(session: Session) -> dict[str, Any]:
    settings = get_push_digest_settings(session)
    if not settings.get("enabled"):
        return {"enabled": False, "sent": [], "skipped": ["disabled"]}

    now = _ist_now()
    day = _ist_today_str(now)
    sent_results: list[dict[str, Any]] = []
    skipped: list[str] = []

    if settings.get("mode") == "interval":
        result = send_interval_digest(session, settings, force=False)
        if result.get("sent"):
            sent_results.append(result)
        else:
            skipped.append(f"interval:{result.get('reason') or 'failed'}")
    else:
        for slot in settings.get("slots") or []:
            slot_id = slot.get("id") or ""
            if not _slot_due(slot, now):
                continue
            if slot_sent_today(session, slot_id, day):
                skipped.append(f"{slot_id}:already_sent")
                continue
            result = send_digest_for_slot(session, slot, force=False)
            if result.get("sent"):
                sent_results.append(result)
            else:
                skipped.append(f"{slot_id}:{result.get('reason') or 'failed'}")

    return {
        "enabled": True,
        "mode": settings.get("mode"),
        "day": day,
        "sent": sent_results,
        "skipped": skipped,
        "digestsSentToday": digests_sent_today(session, day),
        "pushesPerDay": settings.get("pushesPerDay"),
        "intervalMinutes": settings.get("intervalMinutes"),
    }


def schedule_status(session: Session) -> dict[str, Any]:
    settings = get_push_digest_settings(session)
    day = _ist_today_str()
    now = _ist_now()
    mode = settings.get("mode") or "interval"

    next_due: dict[str, Any] | None = None
    interval_due_now = False

    if mode == "interval":
        interval_minutes = int(settings.get("intervalMinutes") or 30)
        last_sent = int(settings.get("lastIntervalSentEpochMillis") or 0)
        bucket = interval_bucket(now, interval_minutes)
        interval_due_now = _interval_due(settings, now) and not interval_sent_for_bucket(
            session, day=day, bucket=bucket
        )
        if last_sent > 0:
            next_at_ms = last_sent + interval_minutes * 60 * 1000
        else:
            next_at_ms = now_ms()
        next_due = {
            "mode": "interval",
            "intervalMinutes": interval_minutes,
            "heading": settings.get("intervalHeading"),
            "atEpochMillis": next_at_ms,
        }
    else:
        slots_out = []
        for slot in settings.get("slots") or []:
            sent = slot_sent_today(session, slot["id"], day)
            parsed = _parse_time_ist(slot.get("timeIst") or "")
            due_soon = _slot_due(slot, now) and not sent
            slots_out.append(
                {
                    **slot,
                    "sentToday": sent,
                    "dueNow": due_soon,
                }
            )
            if parsed and not sent:
                hour, minute = parsed
                slot_dt = now.replace(hour=hour, minute=minute, second=0, microsecond=0)
                if slot_dt < now:
                    slot_dt = slot_dt + timedelta(days=1)
                if next_due is None or slot_dt < datetime.fromtimestamp(
                    next_due["atEpochMillis"] / 1000, tz=_IST
                ):
                    next_due = {
                        "mode": "slots",
                        "slotId": slot["id"],
                        "timeIst": slot["timeIst"],
                        "heading": slot["heading"],
                        "atEpochMillis": int(slot_dt.timestamp() * 1000),
                    }
        settings = {**settings, "slots": slots_out}

    payload = {
        **settings,
        "digestsSentToday": digests_sent_today(session, day),
        "day": day,
        "intervalDueNow": interval_due_now,
        "nextDue": next_due,
    }
    return payload
