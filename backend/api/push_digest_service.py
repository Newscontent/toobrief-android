"""Scheduled daily image digests (admin-configurable IST slots)."""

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
    check_send_allowed,
    queue_notification,
    resolve_push_image_url,
    send_fcm_to_registered_devices,
    send_fcm_to_topic,
)
from notification_templates import LANE_DEFINITIONS, _clip

logger = logging.getLogger("trusted_news.push_digest")

SETTING_KEY = "push_digest"
_IST = timezone(timedelta(hours=5, minutes=30))
_TIME_RE = re.compile(r"^([01]?\d|2[0-3]):([0-5]\d)(?::[0-5]\d)?$")
_WINDOW_MINUTES = 5

DEFAULT_TIME_TEMPLATE = [
    ("09:00", "Morning Mind Fuel", "exam"),
    ("13:00", "Afternoon brief", "ai"),
    ("19:00", "Evening Mind Fuel", "civic"),
    ("11:00", "Midday Mind Fuel", "exam"),
    ("16:00", "Late afternoon brief", "ai"),
    ("20:00", "Night Mind Fuel", "civic"),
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
        "pushesPerDay": 3,
        "slots": _default_slots(3),
    }


def _parse_time_ist(value: str) -> tuple[int, int] | None:
    match = _TIME_RE.match((value or "").strip())
    if not match:
        return None
    return int(match.group(1)), int(match.group(2))


def normalize_push_digest_settings(raw: dict[str, Any] | None) -> dict[str, Any]:
    base = default_push_digest_settings()
    if not isinstance(raw, dict):
        return base

    enabled = bool(raw.get("enabled", True))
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
            heading = str(item.get("heading") or "").strip() or f"Mind Fuel {idx + 1}"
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
        # Resize: keep existing edits, fill from template.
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

    return {"enabled": enabled, "pushesPerDay": pushes, "slots": slots}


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
    normalized = normalize_push_digest_settings(payload)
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


def _digest_variant(slot_id: str, day: str) -> str:
    return f"digest:{slot_id}:{day}"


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


def digests_sent_today(session: Session, day: str | None = None) -> int:
    day = day or _ist_today_str()
    return (
        session.query(NotificationRow.id)
        .filter(NotificationRow.variant.like(f"digest:%:{day}"))
        .filter(NotificationRow.sent.is_(True))
        .count()
    )


def pick_digest_article(session: Session) -> Optional[ArticleRow]:
    """Latest published article with a hero image, not pushed in the last 12h."""
    cutoff_age = now_ms() - 24 * 60 * 60 * 1000
    recent_push_cutoff = now_ms() - 12 * 60 * 60 * 1000
    recently_pushed = {
        row[0]
        for row in session.query(NotificationRow.article_id)
        .filter(NotificationRow.sent.is_(True))
        .filter(NotificationRow.article_id.isnot(None))
        .filter(NotificationRow.created_at_epoch_millis >= recent_push_cutoff)
        .all()
        if row[0]
    }

    query = (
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
            desc(ArticleRow.rank_score),
            desc(ArticleRow.published_at_epoch_millis),
        )
        .limit(40)
    )
    for article in query.all():
        if article.id in recently_pushed:
            continue
        return article
    # Fallback: allow re-use if nothing fresh.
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


def send_digest_for_slot(
    session: Session,
    slot: dict[str, str],
    *,
    force: bool = False,
) -> dict[str, Any]:
    """Send one digest for a slot. Respects rate limit / quiet hours unless force."""
    day = _ist_today_str()
    slot_id = slot.get("id") or "s1"
    if not force and slot_sent_today(session, slot_id, day):
        return {"sent": False, "reason": "already_sent", "slotId": slot_id}

    if not force:
        allowed, reason = check_send_allowed(session)
        if not allowed:
            return {"sent": False, "reason": reason, "slotId": slot_id}

    article = pick_digest_article(session)
    if article is None:
        return {"sent": False, "reason": "no_article", "slotId": slot_id}

    heading = (slot.get("heading") or "Mind Fuel").strip()
    lane = (slot.get("lane") or "breaking").strip().lower()
    if lane not in LANE_DEFINITIONS:
        lane = "breaking"
    topic = LANE_DEFINITIONS[lane]["topic"]

    headline = article.headline or "Today’s brief"
    title = _clip(f"{heading}: {headline}", 80)
    summary = (getattr(article, "why_it_matters", None) or article.summary or headline).strip()
    body = _clip(summary, 140)

    image_url = resolve_push_image_url(session, article=article)
    variant = _digest_variant(slot_id, day)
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
    fcm_data: dict[str, str] = {
        "notificationId": str(row.id),
        "articleId": article.id,
        "lane": lane,
        "variant": variant,
    }
    if image_url:
        fcm_data["imageUrl"] = image_url

    topic_sent = send_fcm_to_topic(topic, title, body, fcm_data)
    device_sent = send_fcm_to_registered_devices(session, title, body, fcm_data)
    sent = bool(topic_sent or device_sent > 0)
    if sent:
        row.sent = True
        session.commit()
        logger.info(
            "Digest sent slot=%s article=%s image=%s devices=%s",
            slot_id,
            article.id,
            bool(image_url),
            device_sent,
        )
    else:
        session.commit()
        logger.warning("Digest queued but FCM inactive slot=%s", slot_id)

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
    }


def run_due_digests(session: Session) -> dict[str, Any]:
    settings = get_push_digest_settings(session)
    if not settings.get("enabled"):
        return {"enabled": False, "sent": [], "skipped": ["disabled"]}

    now = _ist_now()
    day = _ist_today_str(now)
    sent_results: list[dict[str, Any]] = []
    skipped: list[str] = []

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
        "day": day,
        "sent": sent_results,
        "skipped": skipped,
        "digestsSentToday": digests_sent_today(session, day),
        "pushesPerDay": settings.get("pushesPerDay"),
    }


def schedule_status(session: Session) -> dict[str, Any]:
    settings = get_push_digest_settings(session)
    day = _ist_today_str()
    now = _ist_now()
    slots_out = []
    next_due = None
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
            if next_due is None or slot_dt < next_due["at"]:
                next_due = {
                    "slotId": slot["id"],
                    "timeIst": slot["timeIst"],
                    "heading": slot["heading"],
                    "at": slot_dt,
                }

    return {
        **settings,
        "slots": slots_out,
        "digestsSentToday": digests_sent_today(session, day),
        "day": day,
        "nextDue": (
            {
                "slotId": next_due["slotId"],
                "timeIst": next_due["timeIst"],
                "heading": next_due["heading"],
                "atEpochMillis": int(next_due["at"].timestamp() * 1000),
            }
            if next_due
            else None
        ),
    }
