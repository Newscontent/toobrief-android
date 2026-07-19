"""Firebase Cloud Messaging for breaking news (optional).

Supports:
- FCM HTTP v1 via service-account JSON (preferred): FCM_SERVICE_ACCOUNT_FILE
- Legacy server key (fallback): FCM_SERVER_KEY
"""

from __future__ import annotations

import json
import logging
import os
import re
import time
from typing import Any, Optional

import httpx
import jwt

from models import NotificationRow, now_ms

logger = logging.getLogger("trusted_news.notifications")

FCM_SERVER_KEY = os.getenv("FCM_SERVER_KEY", "").strip()
FCM_SERVICE_ACCOUNT_FILE = os.getenv("FCM_SERVICE_ACCOUNT_FILE", "").strip()
FCM_PROJECT_ID = os.getenv("FCM_PROJECT_ID", "").strip()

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


def _send_fcm_http_v1(
    topic: str, title: str, body: str, data: dict | None
) -> bool:
    sa = _load_service_account()
    project_id = _project_id()
    if not sa or not project_id:
        return False

    safe_topic = sanitize_fcm_topic(topic)
    access_token = _get_access_token(sa)
    payload = {
        "message": {
            "topic": safe_topic,
            "data": _build_data_payload(title, body, data),
            "android": {
                "priority": "high",
            },
        }
    }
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


def _send_fcm_legacy(
    topic: str, title: str, body: str, data: dict | None
) -> bool:
    if not FCM_SERVER_KEY:
        return False
    safe_topic = sanitize_fcm_topic(topic)
    payload = {
        "to": f"/topics/{safe_topic}",
        "priority": "high",
        "content_available": True,
        # Data-only: no top-level "notification" so MessagingService always handles display.
        "data": _build_data_payload(title, body, data),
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
    """Send a data-only FCM message so Android can render BigPicture locally."""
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
