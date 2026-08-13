"""Firebase Cloud Messaging for breaking news (optional).

Supports:
- FCM HTTP v1 via service-account JSON (preferred): FCM_SERVICE_ACCOUNT_FILE
- Legacy server key (fallback): FCM_SERVER_KEY

Growth loop extras:
- Lane templates + A/B titles (notification_templates)
- Daily rate limit + quiet hours (IST by default)
"""

from __future__ import annotations

import hashlib
import json
import logging
import os
import re
import time
from datetime import datetime, timezone, timedelta
from typing import Any, Optional

import httpx
import jwt

from models import NotificationRow, now_ms

logger = logging.getLogger("trusted_news.notifications")

FCM_SERVER_KEY = os.getenv("FCM_SERVER_KEY", "").strip()
FCM_SERVICE_ACCOUNT_FILE = os.getenv("FCM_SERVICE_ACCOUNT_FILE", "").strip()
FCM_PROJECT_ID = os.getenv("FCM_PROJECT_ID", "").strip()

# Max successful sends per UTC calendar day (dashboard + breaking combined).
NOTIFICATION_MAX_PER_DAY = int(os.getenv("NOTIFICATION_MAX_PER_DAY", "6"))
# Quiet hours in Asia/Kolkata (22:00–07:00). Set NOTIFICATION_QUIET_HOURS=0 to disable.
NOTIFICATION_QUIET_HOURS = os.getenv("NOTIFICATION_QUIET_HOURS", "1").strip() not in {
    "0",
    "false",
    "False",
    "no",
}
NOTIFICATION_QUIET_START_HOUR = int(os.getenv("NOTIFICATION_QUIET_START_HOUR", "22"))
NOTIFICATION_QUIET_END_HOUR = int(os.getenv("NOTIFICATION_QUIET_END_HOUR", "7"))
# Expire queued FCM so overnight backlog does not dump when the device wakes.
FCM_TTL_SECONDS = int(os.getenv("FCM_TTL_SECONDS", "3600"))
DIGEST_COLLAPSE_KEY = "eyenewz-digest"
_COLLAPSE_KEY_OVERRIDE = "collapseKey"
_IST = timezone(timedelta(hours=5, minutes=30))

_TOPIC_SAFE_RE = re.compile(r"[^a-zA-Z0-9._~%-]+")
_sa_cache: dict[str, Any] | None = None
_token_cache: dict[str, Any] = {"access_token": "", "expires_at": 0.0}


def _load_service_account() -> dict[str, Any] | None:
    global _sa_cache
    if _sa_cache is not None:
        return _sa_cache or None
    path = FCM_SERVICE_ACCOUNT_FILE
    if not path or not os.path.isfile(path):
        _sa_cache = {}
        return None
    try:
        with open(path, encoding="utf-8") as fh:
            data = json.load(fh)
        if data.get("type") != "service_account" or not data.get("private_key"):
            logger.warning("FCM service account file is invalid: %s", path)
            _sa_cache = {}
            return None
        _sa_cache = data
        return data
    except Exception as exc:
        logger.warning("Failed to load FCM service account %s: %s", path, exc)
        _sa_cache = {}
        return None


def _project_id() -> str:
    if FCM_PROJECT_ID:
        return FCM_PROJECT_ID
    sa = _load_service_account()
    if sa:
        return str(sa.get("project_id") or "").strip()
    return ""


FCM_ENABLED = bool(FCM_SERVER_KEY) or bool(_load_service_account())


def sanitize_fcm_topic(topic: str) -> str:
    """Map UI labels like 'Artificial Intelligence' to FCM-safe topic ids."""
    cleaned = _TOPIC_SAFE_RE.sub("_", (topic or "").strip()).strip("._-")
    return (cleaned or "general")[:50]


def _ist_now() -> datetime:
    return datetime.now(_IST)


def is_quiet_hours(now: datetime | None = None) -> bool:
    if not NOTIFICATION_QUIET_HOURS:
        return False
    current = now or _ist_now()
    hour = current.hour
    start = NOTIFICATION_QUIET_START_HOUR % 24
    end = NOTIFICATION_QUIET_END_HOUR % 24
    if start == end:
        return False
    if start > end:
        # e.g. 22 → 7 wraps midnight
        return hour >= start or hour < end
    return start <= hour < end


def pushes_sent_today(session) -> int:
    """Count notifications marked sent since local IST midnight."""
    from sqlalchemy import func

    now = _ist_now()
    midnight = now.replace(hour=0, minute=0, second=0, microsecond=0)
    start_ms = int(midnight.timestamp() * 1000)
    return (
        session.query(func.count(NotificationRow.id))
        .filter(NotificationRow.sent.is_(True))
        .filter(NotificationRow.created_at_epoch_millis >= start_ms)
        .scalar()
        or 0
    )


def check_send_allowed(
    session,
    *,
    skip_daily_cap: bool = False,
    skip_quiet_hours: bool = False,
) -> tuple[bool, str]:
    """Return (allowed, reason). reason is empty when allowed."""
    if not skip_quiet_hours and is_quiet_hours():
        return False, "quiet_hours"
    if not skip_daily_cap and NOTIFICATION_MAX_PER_DAY > 0:
        sent = pushes_sent_today(session)
        if sent >= NOTIFICATION_MAX_PER_DAY:
            return False, f"daily_limit:{sent}/{NOTIFICATION_MAX_PER_DAY}"
    return True, ""


def article_already_notified(session, article_id: str) -> bool:
    """True if this article already has a successfully sent push."""
    article_id = (article_id or "").strip()
    if not article_id:
        return False
    found = (
        session.query(NotificationRow.id)
        .filter(NotificationRow.article_id == article_id)
        .filter(NotificationRow.sent.is_(True))
        .first()
    )
    return found is not None


def _https_url(url: Optional[str]) -> Optional[str]:
    cleaned = (url or "").strip()
    if not cleaned:
        return None
    if cleaned.startswith("https://"):
        return cleaned
    if cleaned.startswith("http://"):
        # Prefer upgrading to https when callers pass plain http.
        return "https://" + cleaned[len("http://") :]
    return None


def resolve_push_image_url(
    session=None,
    *,
    article_id: Optional[str] = None,
    explicit_url: Optional[str] = None,
    article=None,
) -> Optional[str]:
    """Resolve a publicly reachable image URL for FCM BigPicture.

    Preference order:
    1. Explicit HTTPS URL from admin (JPEG/PNG preferred; WebP avoided)
    2. Public API proxy as JPEG (/v1/articles/{id}/image?w=720&fmt=jpeg)
       — FCM tray download does not reliably support WebP
    3. Raw publisher / thumbnail URL when it looks like JPEG/PNG
    """
    explicit = _https_url(explicit_url)
    if explicit:
        lowered = explicit.lower().split("?", 1)[0]
        # Prefer non-WebP for FCM; if explicit is our proxy without fmt, force jpeg.
        if "/v1/articles/" in lowered and "/image" in lowered and "fmt=" not in explicit:
            if "?" in explicit:
                return explicit + "&fmt=jpeg"
            return explicit + "?fmt=jpeg"
        if lowered.endswith(".webp"):
            # Fall through to proxy JPEG when we have an article.
            pass
        else:
            return explicit

    row = article
    if row is None and session is not None and article_id:
        from models import ArticleRow

        row = session.get(ArticleRow, article_id)

    if row is None:
        # Explicit webp with no article — last resort.
        return explicit if explicit else None

    try:
        from media_config import article_image_public_url, public_api_configured

        if public_api_configured() and getattr(row, "id", None):
            # Always JPEG for push — hosted heroes are WebP and break FCM images.
            proxy = article_image_public_url(row.id, width=720, fmt="jpeg")
            return _https_url(proxy) or proxy
    except Exception:
        pass

    for attr in ("image_url", "thumbnail_url", "poster_url", "hosted_image_url"):
        candidate = _https_url(getattr(row, attr, None))
        if not candidate:
            continue
        path = candidate.lower().split("?", 1)[0]
        if path.endswith(".webp"):
            continue
        return candidate
    return explicit if explicit else None


def queue_notification(
    session,
    *,
    title: str,
    body: str,
    article_id: Optional[str] = None,
    image_url: Optional[str] = None,
    topic: str = "breaking",
    lane: str = "",
    variant: str = "",
) -> NotificationRow:
    row = NotificationRow(
        title=title,
        body=body,
        article_id=article_id,
        image_url=image_url,
        sent=False,
        created_at_epoch_millis=now_ms(),
        topic=topic or "breaking",
        lane=lane or "",
        variant=variant or "",
        open_count=0,
    )
    session.add(row)
    session.commit()
    session.refresh(row)
    return row


def record_notification_open(session, notification_id: int | None) -> bool:
    if not notification_id:
        return False
    row = session.get(NotificationRow, int(notification_id))
    if row is None:
        return False
    row.open_count = int(row.open_count or 0) + 1
    session.commit()
    return True


def _build_data_payload(
    title: str, body: str, data: dict | None
) -> dict[str, str]:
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
    return payload_data


def _get_access_token(sa: dict[str, Any]) -> str:
    now = time.time()
    cached = str(_token_cache.get("access_token") or "")
    expires_at = float(_token_cache.get("expires_at") or 0.0)
    if cached and now < expires_at - 60:
        return cached

    issued_at = int(now)
    assertion = jwt.encode(
        {
            "iss": sa["client_email"],
            "sub": sa["client_email"],
            "aud": sa.get("token_uri") or "https://oauth2.googleapis.com/token",
            "iat": issued_at,
            "exp": issued_at + 3600,
            "scope": "https://www.googleapis.com/auth/firebase.messaging",
        },
        sa["private_key"],
        algorithm="RS256",
    )
    response = httpx.post(
        sa.get("token_uri") or "https://oauth2.googleapis.com/token",
        data={
            "grant_type": "urn:ietf:params:oauth:grant-type:jwt-bearer",
            "assertion": assertion,
        },
        timeout=15.0,
    )
    response.raise_for_status()
    payload = response.json()
    access_token = str(payload.get("access_token") or "")
    if not access_token:
        raise RuntimeError("FCM OAuth token response missing access_token")
    expires_in = int(payload.get("expires_in") or 3600)
    _token_cache["access_token"] = access_token
    _token_cache["expires_at"] = now + expires_in
    return access_token


def _collapse_key_for(payload_data: dict[str, str], title: str) -> str:
    """Stable Android tray key so accidental double-sends replace instead of stack."""
    override = str(payload_data.get(_COLLAPSE_KEY_OVERRIDE) or "").strip()
    if override:
        return override[:64]
    article_id = str(payload_data.get("articleId") or "").strip()
    if article_id:
        return f"eyenewz-articleId-{article_id}"[:64]
    digest = hashlib.sha1((title or "eyenewz").encode("utf-8")).hexdigest()[:16]
    return f"eyenewz-title-{digest}"


def _prepare_fcm_data(
    title: str, body: str, data: dict | None
) -> tuple[dict[str, str], str]:
    payload_data = _build_data_payload(title, body, data)
    collapse_key = _collapse_key_for(payload_data, title)
    payload_data.pop(_COLLAPSE_KEY_OVERRIDE, None)
    return payload_data, collapse_key


def _message_envelope(
    *,
    title: str,
    body: str,
    data: dict | None,
    topic: str | None = None,
    token: str | None = None,
) -> dict[str, Any]:
    """Build a data-only FCM message so the app always owns BigPicture + actions."""
    payload_data, collapse_key = _prepare_fcm_data(title, body, data)
    message: dict[str, Any] = {
        "data": payload_data,
        "android": {
            "priority": "high",
            "collapse_key": collapse_key,
            "ttl": f"{max(60, FCM_TTL_SECONDS)}s",
            # Direct boot / data message; client posts the tray notification.
            "direct_boot_ok": True,
        },
    }
    if topic:
        message["topic"] = sanitize_fcm_topic(topic)
    if token:
        message["token"] = token.strip()
    return {"message": message}


def _send_fcm_http_v1_message(payload: dict[str, Any]) -> bool:
    sa = _load_service_account()
    project_id = _project_id()
    if not sa or not project_id:
        return False
    access_token = _get_access_token(sa)
    url = f"https://fcm.googleapis.com/v1/projects/{project_id}/messages:send"
    response = httpx.post(
        url,
        headers={
            "Authorization": f"Bearer {access_token}",
            "Content-Type": "application/json",
        },
        content=json.dumps(payload),
        timeout=15.0,
    )
    response.raise_for_status()
    return True


def _send_fcm_http_v1(
    topic: str, title: str, body: str, data: dict | None
) -> bool:
    return _send_fcm_http_v1_message(
        _message_envelope(title=title, body=body, data=data, topic=topic)
    )


def _send_fcm_legacy(
    topic: str, title: str, body: str, data: dict | None
) -> bool:
    if not FCM_SERVER_KEY:
        return False
    safe_topic = sanitize_fcm_topic(topic)
    payload_data, collapse_key = _prepare_fcm_data(title, body, data)
    # Data-only: no top-level notification block (app builds BigPicture + actions).
    payload = {
        "to": f"/topics/{safe_topic}",
        "priority": "high",
        "content_available": True,
        "collapse_key": collapse_key,
        "time_to_live": max(60, FCM_TTL_SECONDS),
        "data": payload_data,
    }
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


def send_fcm_to_topic(
    topic: str, title: str, body: str, data: dict | None = None
) -> bool:
    """Send data-only FCM to a topic; client builds the tray notification."""
    if not FCM_ENABLED:
        logger.info("FCM disabled; would notify topic=%s title=%s", topic, title)
        return False
    try:
        if _load_service_account() and _project_id():
            return _send_fcm_http_v1(topic, title, body, data)
        return _send_fcm_legacy(topic, title, body, data)
    except Exception as exc:
        logger.warning("FCM send failed: %s", exc)
        return False


def send_fcm_to_token(
    token: str, title: str, body: str, data: dict | None = None
) -> bool:
    """Send a data-only FCM message to one device registration token."""
    token = (token or "").strip()
    if not FCM_ENABLED or not token:
        return False
    try:
        if _load_service_account() and _project_id():
            return _send_fcm_http_v1_message(
                _message_envelope(title=title, body=body, data=data, token=token)
            )
        # Legacy fallback: direct device token (data-only).
        if not FCM_SERVER_KEY:
            return False
        payload_data, collapse_key = _prepare_fcm_data(title, body, data)
        payload = {
            "to": token,
            "priority": "high",
            "content_available": True,
            "collapse_key": collapse_key,
            "time_to_live": max(60, FCM_TTL_SECONDS),
            "data": payload_data,
        }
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
        logger.warning("FCM token send failed: %s", exc)
        return False


def send_fcm_to_registered_devices(
    session,
    title: str,
    body: str,
    data: dict | None = None,
    *,
    limit: int = 200,
) -> int:
    """Fan-out to recent registered Android device tokens (dashboard reliability)."""
    from models import DeviceTokenRow
    from sqlalchemy import desc

    if not FCM_ENABLED:
        return 0
    rows = (
        session.query(DeviceTokenRow.fcm_token)
        .filter(DeviceTokenRow.platform == "android")
        .order_by(desc(DeviceTokenRow.updated_at_epoch_millis))
        .limit(max(1, min(limit, 500)))
        .all()
    )
    sent = 0
    seen: set[str] = set()
    for (token,) in rows:
        cleaned = (token or "").strip()
        if not cleaned or cleaned in seen:
            continue
        seen.add(cleaned)
        if send_fcm_to_token(cleaned, title, body, data):
            sent += 1
    logger.info("FCM device fan-out sent=%s unique=%s", sent, len(seen))
    return sent


def send_fcm_prefer_devices(
    session,
    topic: str,
    title: str,
    body: str,
    data: dict | None = None,
) -> tuple[bool, int]:
    """Send a push once — registered devices first, topic only if none delivered.

    Registered Android installs subscribe to topics *and* register tokens.
    Sending both caused duplicate tray notifications at the same timestamp.
    Returns (topic_sent, device_sent).
    """
    device_sent = send_fcm_to_registered_devices(session, title, body, data)
    topic_sent = False
    if device_sent == 0:
        topic_sent = send_fcm_to_topic(topic, title, body, data)
    return bool(topic_sent), int(device_sent)
