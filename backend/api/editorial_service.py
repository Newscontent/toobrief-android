"""Editorial newsroom: EyeNewz 80-word shorts with compliance checks."""

from __future__ import annotations

import logging
import os
import re
import time
import uuid
from pathlib import Path
from typing import Optional
from urllib.parse import urlparse

import httpx
from sqlalchemy import or_
from sqlalchemy.orm import Session

from media_storage import upload_bytes
from models import (
    AdminActionRow,
    ArticleRow,
    EditorialDraftRow,
    now_ms,
    tags_from_json,
    tags_to_json,
)

logger = logging.getLogger("trusted_news.editorial")

PUBLIC_API_BASE_URL = os.getenv("PUBLIC_API_BASE_URL", "").rstrip("/")
MEDIA_STORAGE_DIR = Path(
    os.getenv("MEDIA_STORAGE_DIR", "/var/lib/trusted_news/media")
)
EDITORIAL_UPLOAD_DIR = MEDIA_STORAGE_DIR / "editorial"
MAX_UPLOAD_BYTES = 3 * 1024 * 1024
ALLOWED_IMAGE_TYPES = {
    "image/jpeg": ".jpg",
    "image/png": ".png",
    "image/webp": ".webp",
}
MIN_SUMMARY_WORDS = 60
MAX_SUMMARY_WORDS = 100
TARGET_SUMMARY_WORDS = 80
MAX_HEADLINE_CHARS = 90
IMAGE_RIGHTS_CHOICES = {
    "uploaded",
    "licensed_stock",
    "press_official",
    "publisher_og_attributed",
}
BANNED_TERMS = {
    "clickbait",
    "you won't believe",
    "shocking",
}


def word_count(text: str) -> int:
    return len(re.findall(r"\b\w+\b", text or ""))


def draft_to_dict(row: EditorialDraftRow) -> dict:
    return {
        "id": row.id,
        "headline": row.headline,
        "summary": row.summary,
        "category": row.category,
        "tags": tags_from_json(row.tags),
        "sourceUrl": row.source_url,
        "sourceName": row.source_name,
        "imageUrl": row.image_url,
        "imageRights": row.image_rights,
        "status": row.status,
        "reviewNote": row.review_note,
        "scheduledAtEpochMillis": row.scheduled_at_epoch_millis,
        "publishedArticleId": row.published_article_id,
        "authoredBy": row.authored_by,
        "reviewedBy": row.reviewed_by,
        "language": row.language,
        "region": row.region,
        "wordCount": word_count(row.summary),
        "createdAtEpochMillis": row.created_at_epoch_millis,
        "updatedAtEpochMillis": row.updated_at_epoch_millis,
        "submittedAtEpochMillis": row.submitted_at_epoch_millis,
        "publishedAtEpochMillis": row.published_at_epoch_millis,
    }


def _log_action(
    session: Session,
    *,
    article_id: str,
    action: str,
    actor: str,
    note: str = "",
    staff_user_id: Optional[str] = None,
) -> None:
    session.add(
        AdminActionRow(
            article_id=article_id,
            action=action,
            actor=actor,
            note=note or None,
            recorded_at_epoch_millis=now_ms(),
            staff_user_id=staff_user_id,
        )
    )


def validate_source_url(url: str) -> str:
    url = (url or "").strip()
    parsed = urlparse(url)
    if parsed.scheme not in {"http", "https"} or not parsed.netloc:
        raise ValueError("sourceUrl must be a valid http(s) URL")
    return url


def lint_draft(
    *,
    headline: str,
    summary: str,
    source_url: str,
    source_name: str,
    image_url: Optional[str],
    image_rights: str,
    session: Optional[Session] = None,
    exclude_draft_id: Optional[str] = None,
) -> list[str]:
    errors: list[str] = []
    headline = (headline or "").strip()
    summary = (summary or "").strip()
    if not headline:
        errors.append("Headline is required")
    elif len(headline) > MAX_HEADLINE_CHARS:
        errors.append(f"Headline must be ≤ {MAX_HEADLINE_CHARS} characters")
    wc = word_count(summary)
    if wc < MIN_SUMMARY_WORDS:
        errors.append(f"Summary must be at least {MIN_SUMMARY_WORDS} words (now {wc})")
    elif wc > MAX_SUMMARY_WORDS:
        errors.append(f"Summary must be at most {MAX_SUMMARY_WORDS} words (now {wc})")
    try:
        validate_source_url(source_url)
    except ValueError as exc:
        errors.append(str(exc))
    if not (source_name or "").strip():
        errors.append("Source name (attribution) is required")
    if image_rights not in IMAGE_RIGHTS_CHOICES:
        errors.append("Invalid imageRights value")
    if not image_url and image_rights != "publisher_og_attributed":
        errors.append("Image is required (or mark publisher OG with attribution)")
    lowered = summary.lower()
    for term in BANNED_TERMS:
        if term in lowered:
            errors.append(f"Banned phrasing detected: '{term}'")
    if session is not None and headline:
        q = session.query(EditorialDraftRow).filter(
            EditorialDraftRow.headline == headline,
            EditorialDraftRow.status.in_(["draft", "in_review", "scheduled", "published"]),
        )
        if exclude_draft_id:
            q = q.filter(EditorialDraftRow.id != exclude_draft_id)
        if q.first():
            errors.append("Duplicate headline among active editorial drafts")
        art = (
            session.query(ArticleRow)
            .filter(
                ArticleRow.headline == headline,
                ArticleRow.publish_status.in_(["published", "pending_review"]),
            )
            .first()
        )
        if art:
            errors.append("Duplicate headline already exists in articles feed")
        if source_url:
            try:
                canonical = validate_source_url(source_url)
                existing_url = (
                    session.query(ArticleRow)
                    .filter(
                        or_(
                            ArticleRow.original_url == canonical,
                            ArticleRow.canonical_url == canonical,
                        ),
                        ArticleRow.publish_status == "published",
                    )
                    .first()
                )
                if existing_url:
                    errors.append("An article with this source URL is already published")
            except ValueError:
                pass
    return errors


def create_draft(
    session: Session,
    *,
    authored_by: str,
    headline: str = "",
    summary: str = "",
    category: str = "general",
    tags: Optional[list[str]] = None,
    source_url: str = "",
    source_name: str = "",
    image_url: Optional[str] = None,
    image_rights: str = "uploaded",
    language: str = "en",
    region: str = "in",
) -> dict:
    row = EditorialDraftRow(
        id=str(uuid.uuid4()),
        headline=(headline or "").strip()[:MAX_HEADLINE_CHARS],
        summary=(summary or "").strip(),
        category=(category or "general").strip().lower(),
        tags=tags_to_json(tags or []),
        source_url=(source_url or "").strip(),
        source_name=(source_name or "").strip(),
        image_url=image_url,
        image_rights=image_rights if image_rights in IMAGE_RIGHTS_CHOICES else "uploaded",
        status="draft",
        authored_by=authored_by,
        language=language or "en",
        region=region or "in",
        created_at_epoch_millis=now_ms(),
        updated_at_epoch_millis=now_ms(),
    )
    session.add(row)
    _log_action(
        session,
        article_id=row.id,
        action="editorial_create",
        actor=authored_by,
        staff_user_id=authored_by,
    )
    session.commit()
    return draft_to_dict(row)


def update_draft(
    session: Session,
    draft_id: str,
    *,
    actor_id: str,
    is_reviewer: bool = False,
    **fields,
) -> dict:
    row = session.query(EditorialDraftRow).filter(EditorialDraftRow.id == draft_id).first()
    if not row:
        raise ValueError("Draft not found")
    if row.status not in {"draft", "rejected"} and not is_reviewer:
        raise ValueError("Only draft/rejected items can be edited by authors")
    if row.authored_by != actor_id and not is_reviewer:
        raise ValueError("You can only edit your own drafts")

    if "headline" in fields and fields["headline"] is not None:
        row.headline = str(fields["headline"]).strip()[:MAX_HEADLINE_CHARS]
    if "summary" in fields and fields["summary"] is not None:
        row.summary = str(fields["summary"]).strip()
    if "category" in fields and fields["category"] is not None:
        row.category = str(fields["category"]).strip().lower()
    if "tags" in fields and fields["tags"] is not None:
        row.tags = tags_to_json(list(fields["tags"]))
    if "sourceUrl" in fields and fields["sourceUrl"] is not None:
        row.source_url = str(fields["sourceUrl"]).strip()
    if "sourceName" in fields and fields["sourceName"] is not None:
        row.source_name = str(fields["sourceName"]).strip()
    if "imageUrl" in fields:
        row.image_url = fields["imageUrl"]
    if "imageRights" in fields and fields["imageRights"] is not None:
        rights = str(fields["imageRights"]).strip()
        if rights not in IMAGE_RIGHTS_CHOICES:
            raise ValueError("Invalid imageRights")
        row.image_rights = rights
    if "language" in fields and fields["language"] is not None:
        row.language = str(fields["language"]).strip() or "en"
    if "region" in fields and fields["region"] is not None:
        row.region = str(fields["region"]).strip() or "in"
    if row.status == "rejected":
        row.status = "draft"
        row.review_note = None
    row.updated_at_epoch_millis = now_ms()
    session.commit()
    return draft_to_dict(row)


def list_drafts(
    session: Session,
    *,
    status: Optional[str] = None,
    authored_by: Optional[str] = None,
    limit: int = 50,
    offset: int = 0,
) -> tuple[list[dict], int]:
    q = session.query(EditorialDraftRow)
    if status:
        q = q.filter(EditorialDraftRow.status == status)
    if authored_by:
        q = q.filter(EditorialDraftRow.authored_by == authored_by)
    total = q.count()
    rows = (
        q.order_by(EditorialDraftRow.updated_at_epoch_millis.desc())
        .offset(max(0, offset))
        .limit(min(200, max(1, limit)))
        .all()
    )
    return [draft_to_dict(r) for r in rows], total


def get_draft(session: Session, draft_id: str) -> dict:
    row = session.query(EditorialDraftRow).filter(EditorialDraftRow.id == draft_id).first()
    if not row:
        raise ValueError("Draft not found")
    return draft_to_dict(row)


def submit_draft(session: Session, draft_id: str, *, actor_id: str) -> dict:
    row = session.query(EditorialDraftRow).filter(EditorialDraftRow.id == draft_id).first()
    if not row:
        raise ValueError("Draft not found")
    if row.authored_by != actor_id:
        raise ValueError("You can only submit your own drafts")
    if row.status not in {"draft", "rejected"}:
        raise ValueError("Draft is not in a submittable state")
    errors = lint_draft(
        headline=row.headline,
        summary=row.summary,
        source_url=row.source_url,
        source_name=row.source_name,
        image_url=row.image_url,
        image_rights=row.image_rights,
        session=session,
        exclude_draft_id=row.id,
    )
    if errors:
        raise ValueError("; ".join(errors))
    row.status = "in_review"
    row.submitted_at_epoch_millis = now_ms()
    row.updated_at_epoch_millis = now_ms()
    _log_action(
        session,
        article_id=row.id,
        action="editorial_submit",
        actor=actor_id,
        staff_user_id=actor_id,
    )
    session.commit()
    return draft_to_dict(row)


def reject_draft(
    session: Session, draft_id: str, *, reviewer_id: str, note: str = ""
) -> dict:
    row = session.query(EditorialDraftRow).filter(EditorialDraftRow.id == draft_id).first()
    if not row:
        raise ValueError("Draft not found")
    if row.status != "in_review":
        raise ValueError("Only in-review drafts can be rejected")
    row.status = "rejected"
    row.review_note = (note or "").strip() or "Needs revision"
    row.reviewed_by = reviewer_id
    row.updated_at_epoch_millis = now_ms()
    _log_action(
        session,
        article_id=row.id,
        action="editorial_reject",
        actor=reviewer_id,
        note=row.review_note,
        staff_user_id=reviewer_id,
    )
    session.commit()
    return draft_to_dict(row)


def _publish_row_to_article(
    session: Session, row: EditorialDraftRow, *, reviewer_id: str
) -> ArticleRow:
    article_id = row.published_article_id or str(uuid.uuid4())
    existing = session.query(ArticleRow).filter(ArticleRow.id == article_id).first()
    publisher_slug = re.sub(r"[^a-z0-9]+", "-", (row.source_name or "editorial").lower()).strip("-")
    if existing:
        article = existing
    else:
        article = ArticleRow(id=article_id)
        session.add(article)

    article.headline = row.headline
    article.summary = row.summary
    article.original_url = row.source_url
    article.canonical_url = row.source_url
    article.publisher_id = f"editorial:{publisher_slug}"[:120]
    article.publisher_name = row.source_name or "EyeNewz Editorial"
    article.publisher_home_url = row.source_url
    article.published_at_epoch_millis = now_ms()
    article.category = row.category or "general"
    article.reading_time_minutes = max(1, word_count(row.summary) // 40)
    article.image_url = row.image_url
    article.hosted_image_url = row.image_url
    article.license = "LicensedSummary"
    article.language = row.language or "en"
    article.region = row.region or "in"
    article.publish_status = "published"
    article.rank_score = 1.0
    article.editor_boost = 0.2
    article.tags = row.tags
    article.origin = "editorial"
    article.image_rights = row.image_rights
    article.authored_by = row.authored_by
    article.editorial_draft_id = row.id
    article.source_name = row.source_name
    article.media_type = "image"

    row.status = "published"
    row.published_article_id = article.id
    row.published_at_epoch_millis = now_ms()
    row.reviewed_by = reviewer_id
    row.scheduled_at_epoch_millis = None
    row.updated_at_epoch_millis = now_ms()
    _log_action(
        session,
        article_id=article.id,
        action="editorial_publish",
        actor=reviewer_id,
        note=f"draft={row.id}",
        staff_user_id=reviewer_id,
    )
    return article


def approve_draft(
    session: Session,
    draft_id: str,
    *,
    reviewer_id: str,
    schedule_at_epoch_millis: Optional[int] = None,
    note: str = "",
) -> dict:
    row = session.query(EditorialDraftRow).filter(EditorialDraftRow.id == draft_id).first()
    if not row:
        raise ValueError("Draft not found")
    if row.status not in {"in_review", "scheduled"}:
        raise ValueError("Draft must be in review (or scheduled) to approve")
    errors = lint_draft(
        headline=row.headline,
        summary=row.summary,
        source_url=row.source_url,
        source_name=row.source_name,
        image_url=row.image_url,
        image_rights=row.image_rights,
        session=session,
        exclude_draft_id=row.id,
    )
    if errors:
        raise ValueError("; ".join(errors))

    if schedule_at_epoch_millis and schedule_at_epoch_millis > now_ms() + 30_000:
        row.status = "scheduled"
        row.scheduled_at_epoch_millis = int(schedule_at_epoch_millis)
        row.reviewed_by = reviewer_id
        row.review_note = (note or "").strip() or None
        row.updated_at_epoch_millis = now_ms()
        _log_action(
            session,
            article_id=row.id,
            action="editorial_schedule",
            actor=reviewer_id,
            note=note,
            staff_user_id=reviewer_id,
        )
        session.commit()
        return draft_to_dict(row)

    _publish_row_to_article(session, row, reviewer_id=reviewer_id)
    session.commit()
    return draft_to_dict(row)


def unpublish_draft(
    session: Session, draft_id: str, *, actor_id: str, reason: str = ""
) -> dict:
    row = session.query(EditorialDraftRow).filter(EditorialDraftRow.id == draft_id).first()
    if not row:
        raise ValueError("Draft not found")
    if not row.published_article_id:
        raise ValueError("Draft has no published article")
    article = (
        session.query(ArticleRow)
        .filter(ArticleRow.id == row.published_article_id)
        .first()
    )
    if article:
        article.publish_status = "unpublished"
    row.status = "unpublished"
    row.updated_at_epoch_millis = now_ms()
    _log_action(
        session,
        article_id=row.published_article_id,
        action="editorial_unpublish",
        actor=actor_id,
        note=reason or "takedown",
        staff_user_id=actor_id,
    )
    session.commit()
    return draft_to_dict(row)


def publish_due_scheduled(session: Session) -> int:
    """Celery: publish scheduled drafts whose time has come."""
    due = (
        session.query(EditorialDraftRow)
        .filter(
            EditorialDraftRow.status == "scheduled",
            EditorialDraftRow.scheduled_at_epoch_millis <= now_ms(),
        )
        .limit(50)
        .all()
    )
    count = 0
    for row in due:
        try:
            reviewer = row.reviewed_by or row.authored_by
            _publish_row_to_article(session, row, reviewer_id=reviewer)
            count += 1
        except Exception:
            logger.exception("Failed to publish scheduled draft %s", row.id)
    if count:
        session.commit()
    return count


def store_editorial_image(
    data: bytes, *, content_type: str, filename_hint: str = ""
) -> str:
    if len(data) > MAX_UPLOAD_BYTES:
        raise ValueError("Image too large (max 3MB)")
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

    # Normalize / lightly resize via Pillow when available.
    try:
        from io import BytesIO
        from PIL import Image

        img = Image.open(BytesIO(data))
        img = img.convert("RGB") if img.mode not in ("RGB", "L") else img
        max_side = 1600
        if max(img.size) > max_side:
            img.thumbnail((max_side, max_side))
        buf = BytesIO()
        if ext == ".png":
            img.save(buf, format="PNG", optimize=True)
            content_type = "image/png"
        elif ext == ".webp":
            img.save(buf, format="WEBP", quality=85)
            content_type = "image/webp"
        else:
            img.save(buf, format="JPEG", quality=85, optimize=True)
            ext, content_type = ".jpg", "image/jpeg"
        data = buf.getvalue()
    except Exception:
        logger.warning("Pillow normalize failed; storing original bytes")

    key = f"editorial/{int(time.time())}_{uuid.uuid4().hex[:10]}{ext}"
    remote = upload_bytes(data, key, content_type=content_type)
    if remote:
        return remote

    EDITORIAL_UPLOAD_DIR.mkdir(parents=True, exist_ok=True)
    local_name = Path(key).name
    local_path = EDITORIAL_UPLOAD_DIR / local_name
    local_path.write_bytes(data)
    public_path = f"/v1/media/editorial/{local_name}"
    if PUBLIC_API_BASE_URL:
        return f"{PUBLIC_API_BASE_URL}{public_path}"
    return public_path


def extract_from_url(url: str) -> dict:
    """Fetch page metadata + optional AI draft summary (human must edit)."""
    url = validate_source_url(url)
    title = ""
    site_name = ""
    description = ""
    og_image = ""
    published = ""

    headers = {
        "User-Agent": "EyeNewzEditorialBot/1.0 (+https://eyenewz.com; newsroom)",
        "Accept": "text/html,application/xhtml+xml",
    }
    with httpx.Client(follow_redirects=True, timeout=20.0) as client:
        resp = client.get(url, headers=headers)
        resp.raise_for_status()
        html = resp.text[:500_000]

    try:
        from bs4 import BeautifulSoup

        soup = BeautifulSoup(html, "html.parser")
        for tag in soup(["script", "style", "noscript"]):
            tag.decompose()
        og_title = soup.find("meta", property="og:title")
        title = (og_title.get("content") if og_title else "") or (
            soup.title.string if soup.title else ""
        )
        title = (title or "").strip()
        og_site = soup.find("meta", property="og:site_name")
        site_name = (og_site.get("content") if og_site else "") or urlparse(url).netloc
        desc = soup.find("meta", property="og:description") or soup.find(
            "meta", attrs={"name": "description"}
        )
        description = (desc.get("content") if desc else "") or ""
        img = soup.find("meta", property="og:image")
        og_image = (img.get("content") if img else "") or ""
        pub = soup.find("meta", property="article:published_time")
        published = (pub.get("content") if pub else "") or ""
        # Collect readable text for AI (capped) — never stored as article body.
        paragraphs = [p.get_text(" ", strip=True) for p in soup.find_all("p")]
        body_text = " ".join(p for p in paragraphs if len(p) > 40)[:4000]
    except Exception as exc:
        logger.warning("HTML parse failed for %s: %s", url, exc)
        body_text = ""
        site_name = urlparse(url).netloc

    draft_summary = ""
    draft_headline = (title or "")[:MAX_HEADLINE_CHARS]
    try:
        draft_summary = _ai_draft_summary(
            headline=title, description=description, body=body_text, source_name=site_name
        )
    except Exception as exc:
        logger.info("AI draft unavailable: %s", exc)
        # Fallback: trim description toward ~80 words.
        words = re.findall(r"\S+", description or body_text)
        draft_summary = " ".join(words[:TARGET_SUMMARY_WORDS])

    return {
        "sourceUrl": url,
        "sourceName": (site_name or "").strip(),
        "title": title,
        "headline": draft_headline,
        "description": description,
        "ogImage": og_image,
        "publishedAt": published,
        "draftSummary": draft_summary,
        "wordCount": word_count(draft_summary),
        "aiAssisted": bool(draft_summary),
        "notice": (
            "AI draft is a starting point only. Rewrite in your own words, "
            "fact-check, and attribute the original source before submitting."
        ),
    }


def _ai_draft_summary(
    *, headline: str, description: str, body: str, source_name: str
) -> str:
    from ai_summary_service import _ai_enabled, _ai_json

    if not _ai_enabled():
        words = re.findall(r"\S+", f"{description} {body}")
        return " ".join(words[:TARGET_SUMMARY_WORDS])

    prompt = f"""You are assisting a news editor. Write an ORIGINAL ~{TARGET_SUMMARY_WORDS}-word
news brief (between {MIN_SUMMARY_WORDS} and {MAX_SUMMARY_WORDS} words) in plain English.
Do NOT copy sentences verbatim from the source. Attribute facts neutrally.
Return JSON only: {{"summary": "...", "headline": "..."}}

Source: {source_name}
Headline: {headline}
Description: {description[:500]}
Excerpt: {body[:2500]}
"""
    with httpx.Client(timeout=45.0) as client:
        data = _ai_json(client, prompt) or {}
    summary = str(data.get("summary") or "").strip()
    if not summary:
        words = re.findall(r"\S+", f"{description} {body}")
        summary = " ".join(words[:TARGET_SUMMARY_WORDS])
    return summary


def editorial_performance(session: Session, days: int = 7) -> dict:
    """Views/shares for editorial-origin articles in the last N days."""
    from models import UserEventRow
    from sqlalchemy import func

    cutoff = now_ms() - days * 24 * 3600 * 1000
    articles = (
        session.query(ArticleRow)
        .filter(ArticleRow.origin == "editorial")
        .order_by(ArticleRow.published_at_epoch_millis.desc())
        .limit(200)
        .all()
    )
    ids = [a.id for a in articles]
    counts: dict[str, dict[str, int]] = {i: {"views": 0, "shares": 0} for i in ids}
    if ids:
        rows = (
            session.query(
                UserEventRow.article_id,
                UserEventRow.event_type,
                func.count(UserEventRow.id),
            )
            .filter(
                UserEventRow.article_id.in_(ids),
                UserEventRow.recorded_at_epoch_millis >= cutoff,
                UserEventRow.event_type.in_(["view", "share"]),
            )
            .group_by(UserEventRow.article_id, UserEventRow.event_type)
            .all()
        )
        for article_id, event_type, cnt in rows:
            bucket = "views" if event_type == "view" else "shares"
            if article_id in counts:
                counts[article_id][bucket] = int(cnt)

    items = []
    for a in articles:
        items.append(
            {
                "id": a.id,
                "headline": a.headline,
                "sourceName": a.source_name or a.publisher_name,
                "publishedAtEpochMillis": a.published_at_epoch_millis,
                "views": counts.get(a.id, {}).get("views", 0),
                "shares": counts.get(a.id, {}).get("shares", 0),
                "publishStatus": a.publish_status,
            }
        )
    return {"days": days, "articles": items}
