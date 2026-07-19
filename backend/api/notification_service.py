"""Firebase Cloud Messaging for breaking news (optional)."""

import json
import logging
import os
import re
from typing import Optional

import httpx

from models import NotificationRow, now_ms

logger = logging.getLogger("trusted_news.notifications")

FCM_SERVER_KEY = os.getenv("FCM_SERVER_KEY", "").strip()
FCM_ENABLED = bool(FCM_SERVER_KEY)
_TOPIC_SAFE_RE = re.compile(r"[^a-zA-Z0-9._~%-]+")


def sanitize_fcm_topic(topic: str) -> str:
    """Map UI labels like 'Artificial Intelligence' to FCM-safe topic ids."""
    cleaned = _TOPIC_SAFE_RE.sub("_", (topic or "").strip()).strip("._-")
    return (cleaned or "general")[:50]


def queue_notification(
    session,
    *,
    title: str,
    body: str,
    article_id: Optional[str] = None,
) -> NotificationRow:
    row = NotificationRow(
        title=title,
        body=body,
        article_id=article_id,
        sent=False,
        created_at_epoch_millis=now_ms(),
    )
    session.add(row)
    session.commit()
    return row


def send_fcm_to_topic(
    topic: str, title: str, body: str, data: dict | None = None
) -> bool:
    """Send a data-only FCM message so Android can render BigPicture locally."""
    if not FCM_ENABLED:
        logger.info("FCM disabled; would notify topic=%s title=%s", topic, title)
        return False
    safe_topic = sanitize_fcm_topic(topic)
    payload_data: dict[str, str] = {
        "title": title,
        "body": body,
    }
    for key, value in (data or {}).items():
        if value is None:
            continue
        text = str(value).strip()
        if text:
            payload_data[str(key)] = text
    payload = {
        "to": f"/topics/{safe_topic}",
        "priority": "high",
        "content_available": True,
        # Data-only: no top-level "notification" so MessagingService always handles display.
        "data": payload_data,
    }
    try:
        response = httpx.post(
            "https://fcm.googleapis.com/fcm/send",
            headers={
                "Authorization": f"key={FCM_SERVER_KEY}",
                "Content-Type": "application/json",
            },
            content=json.dumps(payload),
            timeout=15.0,
        )
        response.raise_for_status()
        return True
    except Exception as exc:
        logger.warning("FCM send failed: %s", exc)
        return False
