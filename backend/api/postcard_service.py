"""In-feed share postcard CMS: CRUD, upload, active listing, event counters."""

from __future__ import annotations

import os
import re
import time
import uuid
from pathlib import Path
from typing import Any, Optional

from sqlalchemy.orm import Session

from media_config import PUBLIC_API_BASE_URL
from media_storage import upload_bytes
from models import PostcardRow, UserEventRow, now_ms

DEFAULT_SHARE_BASE = (
    os.getenv("POSTCARD_SHARE_BASE_URL", "https://eyenewz.com").strip().rstrip("/")
)
MEDIA_STORAGE_DIR = Path(os.getenv("MEDIA_STORAGE_DIR", "/var/lib/trusted_news/media"))
POSTCARD_UPLOAD_DIR = MEDIA_STORAGE_DIR / "postcards"
ALLOWED_IMAGE_TYPES = {
    "image/jpeg": ".jpg",
    "image/png": ".png",
    "image/webp": ".webp",
}
MAX_UPLOAD_BYTES = 2 * 1024 * 1024


def _slug(value: str) -> str:
    cleaned = re.sub(r"[^a-zA-Z0-9_-]+", "-", value.strip().lower()).strip("-")
    return cleaned[:40] or "postcard"


def share_link_for(postcard_id: str) -> str:
    base = DEFAULT_SHARE_BASE or "https://eyenewz.com"
    return (
        f"{base}/?utm_source=eyenewz_app&utm_medium=postcard"
        f"&utm_campaign=share_app&utm_content={postcard_id}"
    )


def postcard_to_dict(
    row: PostcardRow, *, include_stats: bool = False
) -> dict[str, Any]:
    payload: dict[str, Any] = {
        "id": row.id,
        "title": row.title,
        "imageUrl": row.image_url,
        "shareText": row.share_text or "",
        "ctaLabel": row.cta_label or "Share App",
        "enabled": bool(row.enabled),
        "sortOrder": int(row.sort_order or 0),
        "insertEveryN": int(row.insert_every_n or 8),
        "startsAtEpochMillis": row.starts_at_epoch_millis,
        "endsAtEpochMillis": row.ends_at_epoch_millis,
        "shareUrl": share_link_for(row.id),
        "createdAtEpochMillis": row.created_at_epoch_millis,
        "updatedAtEpochMillis": row.updated_at_epoch_millis,
    }
    if include_stats:
        payload["viewCount"] = int(row.view_count or 0)
        payload["shareCount"] = int(row.share_count or 0)
    return payload


def list_postcards(session: Session) -> list[dict[str, Any]]:
    rows = (
        session.query(PostcardRow)
        .order_by(
            PostcardRow.sort_order.asc(), PostcardRow.updated_at_epoch_millis.desc()
        )
        .all()
    )
    return [postcard_to_dict(row, include_stats=True) for row in rows]


def list_active_postcards(session: Session) -> list[dict[str, Any]]:
    now = now_ms()
    rows = (
        session.query(PostcardRow)
        .filter(PostcardRow.enabled.is_(True))
        .order_by(
            PostcardRow.sort_order.asc(), PostcardRow.updated_at_epoch_millis.desc()
        )
        .all()
    )
    active: list[dict[str, Any]] = []
    for row in rows:
        if row.starts_at_epoch_millis and row.starts_at_epoch_millis > now:
            continue
        if row.ends_at_epoch_millis and row.ends_at_epoch_millis < now:
            continue
        if not (row.image_url or "").strip():
            continue
        active.append(postcard_to_dict(row))
    return active


def create_postcard(
    session: Session,
    *,
    title: str,
    image_url: str,
    share_text: str = "",
    cta_label: str = "Share App",
    enabled: bool = False,
    sort_order: int = 0,
    insert_every_n: int = 8,
    starts_at_epoch_millis: Optional[int] = None,
    ends_at_epoch_millis: Optional[int] = None,
) -> PostcardRow:
    now = now_ms()
    postcard_id = f"pc_{_slug(title)}_{uuid.uuid4().hex[:8]}"
    row = PostcardRow(
        id=postcard_id,
        title=title.strip() or "Share postcard",
        image_url=image_url.strip(),
        share_text=(
            share_text.strip()
            or "Mind Fuel for India — short news that actually teaches you something."
        ),
        cta_label=(cta_label.strip() or "Share App"),
        enabled=enabled,
        sort_order=sort_order,
        insert_every_n=max(1, min(int(insert_every_n or 8), 50)),
        starts_at_epoch_millis=starts_at_epoch_millis,
        ends_at_epoch_millis=ends_at_epoch_millis,
        created_at_epoch_millis=now,
        updated_at_epoch_millis=now,
    )
    session.add(row)
    session.commit()
    session.refresh(row)
    return row


def update_postcard(
    session: Session,
    postcard_id: str,
    *,
    title: Optional[str] = None,
    image_url: Optional[str] = None,
    share_text: Optional[str] = None,
    cta_label: Optional[str] = None,
    enabled: Optional[bool] = None,
    sort_order: Optional[int] = None,
    insert_every_n: Optional[int] = None,
    starts_at_epoch_millis: Optional[int] = None,
    ends_at_epoch_millis: Optional[int] = None,
    clear_starts_at: bool = False,
    clear_ends_at: bool = False,
) -> PostcardRow:
    row = session.get(PostcardRow, postcard_id)
    if row is None:
        raise ValueError("Postcard not found")
    if title is not None:
        row.title = title.strip() or row.title
    if image_url is not None:
        row.image_url = image_url.strip()
    if share_text is not None:
        row.share_text = share_text.strip()
    if cta_label is not None:
        row.cta_label = cta_label.strip() or "Share App"
    if enabled is not None:
        row.enabled = enabled
    if sort_order is not None:
        row.sort_order = int(sort_order)
    if insert_every_n is not None:
        row.insert_every_n = max(1, min(int(insert_every_n), 50))
    if clear_starts_at:
        row.starts_at_epoch_millis = None
    elif starts_at_epoch_millis is not None:
        row.starts_at_epoch_millis = starts_at_epoch_millis
    if clear_ends_at:
        row.ends_at_epoch_millis = None
    elif ends_at_epoch_millis is not None:
        row.ends_at_epoch_millis = ends_at_epoch_millis
    row.updated_at_epoch_millis = now_ms()
    session.commit()
    session.refresh(row)
    return row


def delete_postcard(session: Session, postcard_id: str) -> None:
    row = session.get(PostcardRow, postcard_id)
    if row is None:
        raise ValueError("Postcard not found")
    session.delete(row)
    session.commit()


def store_postcard_image(
    data: bytes, *, content_type: str, filename_hint: str = ""
) -> str:
    if len(data) > MAX_UPLOAD_BYTES:
        raise ValueError("Image too large (max 2MB)")
    ext = ALLOWED_IMAGE_TYPES.get(content_type.lower())
    if ext is None:
        hint = (filename_hint or "").lower()
        if hint.endswith(".png"):
            ext, content_type = ".png", "image/png"
        elif hint.endswith(".webp"):
            ext, content_type = ".webp", "image/webp"
        elif hint.endswith(".jpg") or hint.endswith(".jpeg"):
            ext, content_type = ".jpg", "image/jpeg"
        else:
            raise ValueError("Only JPEG, PNG, or WebP images are allowed")

    key = f"postcards/{int(time.time())}_{uuid.uuid4().hex[:10]}{ext}"
    remote = upload_bytes(data, key, content_type=content_type)
    if remote:
        return remote

    POSTCARD_UPLOAD_DIR.mkdir(parents=True, exist_ok=True)
    local_name = Path(key).name
    local_path = POSTCARD_UPLOAD_DIR / local_name
    local_path.write_bytes(data)
    public_path = f"/v1/media/postcards/{local_name}"
    if PUBLIC_API_BASE_URL:
        return f"{PUBLIC_API_BASE_URL}{public_path}"
    return public_path


def record_postcard_event(
    session: Session,
    *,
    postcard_id: str,
    device_id: str,
    action: str,
) -> None:
    normalized = action.strip().lower()
    if normalized not in {"view", "share"}:
        raise ValueError("action must be view or share")
    row = session.get(PostcardRow, postcard_id)
    if row is None:
        raise ValueError("Postcard not found")
    if normalized == "view":
        row.view_count = int(row.view_count or 0) + 1
        event_type = "postcard_view"
    else:
        row.share_count = int(row.share_count or 0) + 1
        event_type = "postcard_share"
    row.updated_at_epoch_millis = now_ms()
    session.add(
        UserEventRow(
            device_id=device_id or "anonymous",
            article_id=postcard_id,
            event_type=event_type,
            metadata_json=None,
            recorded_at_epoch_millis=now_ms(),
        )
    )
    session.commit()


WEEKLY_CADENCE = {
    "packsPerWeek": 1,
    "variantsPerPack": 3,
    "channels": ["whatsapp", "telegram", "in_app_postcard"],
    "utmMedium": "postcard",
    "hint": (
        "Ship one Mind Fuel postcard pack each week: 1 hero + 2 AI text variants. "
        "Rotate Exam / AI / Civic themes. Track shareCount and utm_content installs."
    ),
}


def generate_share_text_variants(
    *,
    title: str,
    base_share_text: str = "",
    count: int = 3,
) -> list[dict[str, str]]:
    """Template-based creative variants (AI-assisted ops without requiring Gemini)."""
    clean_title = " ".join((title or "EyeNewz").split())[:80]
    base = " ".join(
        (
            base_share_text
            or "Mind Fuel for India — short news that actually teaches you something."
        ).split()
    )
    templates = [
        base,
        f"{clean_title}\n\n{base}\n\nGet EyeNewz →",
        f"Replace 20 min of doomscroll with 8 min of Mind Fuel.\n\n{clean_title}",
        f"Exam / AI / civic briefs in 60 words.\n\n{clean_title}\n{base}",
        f"Shared from EyeNewz — {clean_title}. Worth one forward.",
    ]
    seen: set[str] = set()
    variants: list[dict[str, str]] = []
    for idx, text in enumerate(templates):
        if text in seen:
            continue
        seen.add(text)
        variants.append({"id": f"v{idx + 1}", "shareText": text})
        if len(variants) >= max(1, min(count, 5)):
            break
    return variants


def weekly_cadence_status(session: Session) -> dict:
    """Ops helper: whether an enabled postcard was touched this ISO week."""
    now = now_ms()
    import time as _time

    gm = _time.gmtime(now / 1000)
    weekday = gm.tm_wday % 7  # Mon=0
    week_start = now - weekday * 86_400_000
    week_start = week_start - (week_start % 86_400_000)
    active = list_active_postcards(session)
    updated_this_week = (
        session.query(PostcardRow)
        .filter(PostcardRow.updated_at_epoch_millis >= week_start)
        .count()
    )
    return {
        **WEEKLY_CADENCE,
        "activeCount": len(active),
        "updatedThisWeek": int(updated_this_week),
        "needsNewPack": updated_this_week == 0,
    }
