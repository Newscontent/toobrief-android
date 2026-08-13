"""Queries and helpers for the EyeNewz Tech vertical."""

from __future__ import annotations

import json
import re
import uuid
from typing import Iterable, Optional

from sqlalchemy import desc, func
from sqlalchemy.orm import Session

from models import (
    AiModelRow,
    ArticleRow,
    TechWaitlistRow,
    now_ms,
    tags_from_json,
)
from tech_seed import SEED_AI_MODELS

TECH_ORIGIN = "https://tech.eyenewz.com"
PLAY_STORE_URL = (
    "https://play.google.com/store/apps/details?id=com.prod.contentnews"
)

NEWS_CATEGORIES = [
    "Technology",
    "Android",
    "Apple",
    "Google",
    "Microsoft",
    "Startups",
    "Cybersecurity",
    "Gaming",
]
BLOG_PUBLISHER_IDS = [
    "openai-blog",
    "anthropic-news",
    "huggingface-blog",
    "nvidia-blog",
    "google-ai-blog",
    "google-deepmind",
    "meta-ai-blog",
    "github-blog",
    "aws-blog",
    "jetbrains-kotlin",
    "microsoft-devblogs",
    "cloudflare-blog",
    "stackoverflow-blog",
]
MODELS_NEWS_CATEGORIES = [
    "ArtificialIntelligence",
    "MachineLearning",
    "OpenAI",
    "Anthropic",
    "Nvidia",
]
SPACE_CATEGORIES = ["Space", "Science", "Robotics"]

_EMAIL_RE = re.compile(r"^[^@\s]+@[^@\s]+\.[^@\s]+$")
_SLUG_RE = re.compile(r"[^a-z0-9]+")


def slugify(value: str) -> str:
    slug = _SLUG_RE.sub("-", (value or "").strip().lower()).strip("-")
    return slug[:80] or "model"


def normalize_email(value: str) -> str:
    return (value or "").strip().lower()


def is_valid_email(value: str) -> bool:
    email = normalize_email(value)
    return bool(email) and bool(_EMAIL_RE.match(email)) and len(email) <= 254


def _json_list(raw: Optional[str]) -> list[str]:
    return [item for item in tags_from_json(raw) if item]


def model_to_dict(row: AiModelRow) -> dict:
    return {
        "id": row.id,
        "slug": row.slug,
        "name": row.name,
        "vendor": row.vendor,
        "releasedAt": row.released_at,
        "status": row.status,
        "pricing": row.pricing,
        "contextWindow": row.context_window,
        "modalities": _json_list(row.modalities),
        "bestFor": row.best_for,
        "simpleTake": row.simple_take,
        "proTake": row.pro_take,
        "websiteUrl": row.website_url,
        "relatedCategories": _json_list(row.related_categories),
        "published": bool(row.published),
        "sortOrder": int(row.sort_order or 0),
        "pageUrl": f"{TECH_ORIGIN}/models/{row.slug}",
    }


def article_to_card(row: ArticleRow) -> dict:
    image = (
        getattr(row, "hosted_image_url", None)
        or row.image_url
        or getattr(row, "poster_url", None)
        or getattr(row, "thumbnail_url", None)
    )
    return {
        "id": row.id,
        "headline": row.headline,
        "summary": row.summary,
        "originalUrl": row.original_url,
        "publisherId": row.publisher_id,
        "publisherName": row.publisher_name,
        "publisherHomeUrl": row.publisher_home_url,
        "publishedAtEpochMillis": int(row.published_at_epoch_millis),
        "category": row.category,
        "readingTimeMinutes": int(row.reading_time_minutes or 2),
        "imageUrl": image,
        "mediaType": getattr(row, "media_type", None) or "image",
        "videoUrl": getattr(row, "hosted_video_url", None)
        or getattr(row, "video_url", None),
        "whyItMatters": getattr(row, "why_it_matters", None),
        "takeaways": tags_from_json(getattr(row, "takeaways", None)),
        "license": row.license,
        "storyUrl": f"{TECH_ORIGIN}/story/{row.id}",
        "appUrl": f"https://eyenewz.com/a/{row.id}",
    }


def _published_articles(session: Session):
    return session.query(ArticleRow).filter(ArticleRow.publish_status == "published")


def list_articles_by_categories(
    session: Session,
    categories: Iterable[str],
    *,
    limit: int = 12,
    require_image: bool = True,
) -> list[ArticleRow]:
    cats = [c for c in categories if c]
    if not cats:
        return []
    query = _published_articles(session).filter(ArticleRow.category.in_(cats))
    if require_image:
        query = query.filter(
            func.coalesce(ArticleRow.image_url, ArticleRow.poster_url, "") != ""
        )
    return (
        query.order_by(desc(ArticleRow.published_at_epoch_millis))
        .limit(limit)
        .all()
    )


def list_blog_articles(session: Session, *, limit: int = 12) -> list[ArticleRow]:
    return (
        _published_articles(session)
        .filter(ArticleRow.publisher_id.in_(BLOG_PUBLISHER_IDS))
        .order_by(desc(ArticleRow.published_at_epoch_millis))
        .limit(limit)
        .all()
    )


def list_video_articles(session: Session, *, limit: int = 12) -> list[ArticleRow]:
    return (
        _published_articles(session)
        .filter(ArticleRow.media_type == "video")
        .order_by(desc(ArticleRow.published_at_epoch_millis))
        .limit(limit)
        .all()
    )


def get_article(session: Session, article_id: str) -> Optional[ArticleRow]:
    row = session.get(ArticleRow, article_id)
    if row is None or row.publish_status != "published":
        return None
    return row


def list_models(session: Session, *, published_only: bool = True) -> list[AiModelRow]:
    query = session.query(AiModelRow)
    if published_only:
        query = query.filter(AiModelRow.published.is_(True))
    return query.order_by(AiModelRow.sort_order.asc(), AiModelRow.name.asc()).all()


def get_model_by_slug(session: Session, slug: str) -> Optional[AiModelRow]:
    return (
        session.query(AiModelRow)
        .filter(AiModelRow.slug == slug, AiModelRow.published.is_(True))
        .one_or_none()
    )


def related_news_for_model(
    session: Session, model: AiModelRow, *, limit: int = 8
) -> list[ArticleRow]:
    cats = _json_list(model.related_categories) or MODELS_NEWS_CATEGORIES
    return list_articles_by_categories(session, cats, limit=limit)


def home_payload(session: Session) -> dict:
    latest = list_articles_by_categories(session, NEWS_CATEGORIES, limit=10)
    blogs = list_blog_articles(session, limit=6)
    videos = list_video_articles(session, limit=6)
    space = list_articles_by_categories(session, SPACE_CATEGORIES, limit=6)
    models = list_models(session)
    hero = latest[0] if latest else None
    rest = latest[1:] if latest else []
    return {
        "hero": article_to_card(hero) if hero else None,
        "latest": [article_to_card(row) for row in rest],
        "blogs": [article_to_card(row) for row in blogs],
        "videos": [article_to_card(row) for row in videos],
        "space": [article_to_card(row) for row in space],
        "models": [model_to_dict(row) for row in models],
        "playStoreUrl": PLAY_STORE_URL,
        "getAppUrl": f"{TECH_ORIGIN}/get",
        "generatedAtEpochMillis": now_ms(),
    }


def section_payload(session: Session, section: str, *, limit: int = 24) -> dict:
    key = (section or "news").strip().lower()
    if key == "blogs":
        rows = list_blog_articles(session, limit=limit)
        title = "Blogs"
    elif key == "videos":
        rows = list_video_articles(session, limit=limit)
        title = "Videos"
    elif key == "space":
        rows = list_articles_by_categories(session, SPACE_CATEGORIES, limit=limit)
        title = "Space"
    elif key == "models-news":
        rows = list_articles_by_categories(
            session, MODELS_NEWS_CATEGORIES, limit=limit
        )
        title = "LLM news"
    else:
        rows = list_articles_by_categories(session, NEWS_CATEGORIES, limit=limit)
        title = "Tech news"
    return {
        "section": key,
        "title": title,
        "articles": [article_to_card(row) for row in rows],
        "generatedAtEpochMillis": now_ms(),
    }


def seed_ai_models(session: Session, *, overwrite: bool = False) -> int:
    """Insert missing seed cards. Does not clobber editor edits unless overwrite."""
    existing = {row.slug: row for row in session.query(AiModelRow).all()}
    created = 0
    stamp = now_ms()
    for index, item in enumerate(SEED_AI_MODELS):
        slug = slugify(str(item["slug"]))
        payload = {
            "name": item["name"],
            "vendor": item["vendor"],
            "released_at": item.get("released_at"),
            "status": item.get("status") or "ga",
            "pricing": item.get("pricing") or "api",
            "context_window": item.get("context_window"),
            "modalities": json.dumps(item.get("modalities") or []),
            "best_for": item.get("best_for"),
            "simple_take": item.get("simple_take"),
            "pro_take": item.get("pro_take"),
            "website_url": item.get("website_url"),
            "related_categories": json.dumps(item.get("related_categories") or []),
            "published": True,
            "sort_order": int(item.get("sort_order") or (index + 1) * 10),
            "updated_at_epoch_millis": stamp,
        }
        row = existing.get(slug)
        if row is None:
            row = AiModelRow(
                id=str(uuid.uuid4()),
                slug=slug,
                created_at_epoch_millis=stamp,
                **payload,
            )
            session.add(row)
            created += 1
        elif overwrite:
            for key, value in payload.items():
                setattr(row, key, value)
    session.commit()
    return created


def upsert_model(session: Session, data: dict, *, model_id: Optional[str] = None) -> AiModelRow:
    stamp = now_ms()
    slug = slugify(str(data.get("slug") or data.get("name") or ""))
    if model_id:
        row = session.get(AiModelRow, model_id)
        if row is None:
            raise KeyError("model not found")
    else:
        row = AiModelRow(
            id=str(uuid.uuid4()),
            slug=slug,
            created_at_epoch_millis=stamp,
            name="",
            vendor="",
        )
        session.add(row)

    if "slug" in data or not model_id:
        clash = (
            session.query(AiModelRow)
            .filter(AiModelRow.slug == slug, AiModelRow.id != row.id)
            .first()
        )
        if clash:
            raise ValueError(f"Slug '{slug}' is already in use")
        row.slug = slug
    if "name" in data or not model_id:
        row.name = str(data.get("name") or "").strip() or row.slug
    if "vendor" in data or not model_id:
        row.vendor = str(data.get("vendor") or "").strip() or "Unknown"
    if "releasedAt" in data:
        row.released_at = data.get("releasedAt")
    if "status" in data:
        row.status = str(data.get("status") or "ga")
    if "pricing" in data:
        row.pricing = str(data.get("pricing") or "api")
    if "contextWindow" in data:
        row.context_window = data.get("contextWindow")
    if "modalities" in data:
        mods = data.get("modalities") or []
        row.modalities = json.dumps(mods if isinstance(mods, list) else [])
    if "bestFor" in data:
        row.best_for = data.get("bestFor")
    if "simpleTake" in data:
        row.simple_take = data.get("simpleTake")
    if "proTake" in data:
        row.pro_take = data.get("proTake")
    if "websiteUrl" in data:
        row.website_url = data.get("websiteUrl")
    if "relatedCategories" in data:
        cats = data.get("relatedCategories") or []
        row.related_categories = json.dumps(cats if isinstance(cats, list) else [])
    if "published" in data:
        row.published = bool(data.get("published"))
    if "sortOrder" in data:
        row.sort_order = int(data.get("sortOrder") or 0)
    row.updated_at_epoch_millis = stamp
    session.commit()
    session.refresh(row)
    return row


def delete_model(session: Session, model_id: str) -> None:
    row = session.get(AiModelRow, model_id)
    if row is None:
        raise KeyError("model not found")
    session.delete(row)
    session.commit()


def add_waitlist(
    session: Session,
    email: str,
    *,
    platform: str = "ios",
    user_agent: str = "",
) -> tuple[TechWaitlistRow, bool]:
    normalized = normalize_email(email)
    if not is_valid_email(normalized):
        raise ValueError("Enter a valid email address")
    existing = (
        session.query(TechWaitlistRow)
        .filter(TechWaitlistRow.email == normalized)
        .one_or_none()
    )
    if existing:
        return existing, False
    row = TechWaitlistRow(
        id=str(uuid.uuid4()),
        email=normalized,
        platform=(platform or "ios").strip()[:32] or "ios",
        user_agent=(user_agent or "")[:500],
        created_at_epoch_millis=now_ms(),
    )
    session.add(row)
    session.commit()
    return row, True
