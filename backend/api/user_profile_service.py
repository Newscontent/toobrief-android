"""Persisted user preferences for personalization."""

import json

from sqlalchemy.orm import Session

from models import UserProfileRow, now_ms


def _json_list(values: list[str]) -> str:
    return json.dumps(values)


def _parse_list(raw: str | None) -> list[str]:
    if not raw:
        return []
    try:
        value = json.loads(raw)
        return [str(item) for item in value] if isinstance(value, list) else []
    except json.JSONDecodeError:
        return []


def upsert_user_profile(
    session: Session,
    *,
    device_id: str,
    favorite_topics: list[str] | None = None,
    hidden_categories: list[str] | None = None,
    blocked_publisher_ids: list[str] | None = None,
    blocked_keywords: list[str] | None = None,
    language: str | None = None,
    region: str | None = None,
    city: str | None = None,
) -> UserProfileRow:
    row = session.get(UserProfileRow, device_id)
    normalized_city = (city or "").strip()[:80] or None
    if row is None:
        row = UserProfileRow(
            device_id=device_id,
            favorite_topics=_json_list(favorite_topics or []),
            hidden_categories=_json_list(hidden_categories or []),
            blocked_publisher_ids=_json_list(blocked_publisher_ids or []),
            blocked_keywords=_json_list(blocked_keywords or []),
            language=language or "en",
            region=region or "global",
            city=normalized_city,
            updated_at_epoch_millis=now_ms(),
        )
        session.add(row)
    else:
        if favorite_topics is not None:
            row.favorite_topics = _json_list(favorite_topics)
        if hidden_categories is not None:
            row.hidden_categories = _json_list(hidden_categories)
        if blocked_publisher_ids is not None:
            row.blocked_publisher_ids = _json_list(blocked_publisher_ids)
        if blocked_keywords is not None:
            row.blocked_keywords = _json_list(blocked_keywords)
        if language is not None:
            row.language = language
        if region is not None:
            row.region = region
        # Sync always includes city; blank clears local preference.
        row.city = normalized_city
        row.updated_at_epoch_millis = now_ms()
    session.commit()
    return row


def get_user_profile(session: Session, device_id: str) -> UserProfileRow | None:
    if not device_id or device_id == "anonymous":
        return None
    return session.get(UserProfileRow, device_id)


def favorite_topics_for_device(session: Session, device_id: str) -> list[str]:
    profile = get_user_profile(session, device_id)
    if profile is None:
        return []
    return _parse_list(profile.favorite_topics)
