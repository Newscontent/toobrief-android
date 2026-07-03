import os
import time
from typing import Optional

import httpx
from apscheduler.schedulers.background import BackgroundScheduler
from fastapi import FastAPI, HTTPException, Query
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import RedirectResponse, Response
from pydantic import BaseModel
from sqlalchemy import desc, or_
from sqlalchemy.orm import Session

from ingest import (
    OG_USER_AGENT,
    backfill_missing_images,
    ingest_all_feeds,
    resolve_article_image_url,
)
from models import ArticleRow, create_session_factory
from security import (
    ApiKeyMiddleware,
    RateLimitMiddleware,
    allowed_origins,
    configure_logging,
)

configure_logging()

DATABASE_URL = os.getenv(
    "DATABASE_URL",
    "postgresql://news:news@postgres:5432/trusted_news",
)

SessionLocal = create_session_factory(DATABASE_URL)

app = FastAPI(title="Trusted News API", version="1.0.0")

origins = allowed_origins()
app.add_middleware(
    CORSMiddleware,
    allow_origins=origins,
    allow_methods=["GET", "POST"],
    allow_headers=["*"],
)

api_key = os.getenv("API_KEY", "").strip() or None
rate_limit = int(os.getenv("RATE_LIMIT_PER_MINUTE", "120"))
app.add_middleware(RateLimitMiddleware, limit_per_minute=rate_limit)
if api_key:
    app.add_middleware(ApiKeyMiddleware, api_key=api_key)


class ArticleDto(BaseModel):
    id: str
    headline: str
    summary: str
    originalUrl: str
    publisherId: str
    publisherName: str
    publisherHomeUrl: str
    publishedAtEpochMillis: int
    category: str
    readingTimeMinutes: int
    imageUrl: Optional[str] = None
    license: str


class FeedResponse(BaseModel):
    articles: list[ArticleDto]
    nextCursor: Optional[str] = None
    generatedAtEpochMillis: int


class UserStateSyncRequest(BaseModel):
    savedArticleIds: list[str] = []
    readArticleIds: list[str] = []
    hiddenCategories: list[str] = []
    blockedPublisherIds: list[str] = []
    blockedKeywords: list[str] = []
    favoriteTopics: list[str] = []
    dailyDigestEnabled: bool = False


class UserStateSyncResponse(BaseModel):
    accepted: bool
    serverTimeEpochMillis: int


def _row_to_dto(row: ArticleRow) -> ArticleDto:
    return ArticleDto(
        id=row.id,
        headline=row.headline,
        summary=row.summary,
        originalUrl=row.original_url,
        publisherId=row.publisher_id,
        publisherName=row.publisher_name,
        publisherHomeUrl=row.publisher_home_url,
        publishedAtEpochMillis=row.published_at_epoch_millis,
        category=row.category,
        readingTimeMinutes=int(row.reading_time_minutes),
        imageUrl=row.image_url,
        license=row.license,
    )


def _apply_filters(
    query,
    hidden_categories: set[str],
    blocked_publishers: set[str],
    blocked_keywords: set[str],
):
    if hidden_categories:
        query = query.filter(~ArticleRow.category.in_(hidden_categories))
    if blocked_publishers:
        query = query.filter(~ArticleRow.publisher_id.in_(blocked_publishers))
    rows = query.all()
    if not blocked_keywords:
        return rows
    filtered = []
    for row in rows:
        haystack = f"{row.headline} {row.summary}".lower()
        if any(keyword.lower() in haystack for keyword in blocked_keywords):
            continue
        filtered.append(row)
    return filtered


@app.on_event("startup")
def startup() -> None:
    with SessionLocal() as session:
        ingest_all_feeds(session)

    scheduler = BackgroundScheduler()
    scheduler.add_job(
        lambda: _scheduled_ingest(),
        "interval",
        minutes=int(os.getenv("INGEST_INTERVAL_MINUTES", "10")),
        id="rss_ingest",
        replace_existing=True,
    )
    scheduler.start()
    app.state.scheduler = scheduler


def _scheduled_ingest() -> None:
    with SessionLocal() as session:
        ingest_all_feeds(session)


@app.get("/health")
def health():
    return {"status": "ok", "time": int(time.time() * 1000)}


@app.get("/v1/feed", response_model=FeedResponse)
def get_feed(
    cursor: Optional[str] = None,
    pageSize: int = Query(default=30, ge=1, le=100),
    hiddenCategories: str = Query(default=""),
    blockedPublisherIds: str = Query(default=""),
    blockedKeywords: str = Query(default=""),
):
    hidden = {value for value in hiddenCategories.split(",") if value}
    blocked_publishers = {value for value in blockedPublisherIds.split(",") if value}
    blocked_keywords = {value for value in blockedKeywords.split(",") if value}

    with SessionLocal() as session:
        cutoff_ms = int((time.time() - 30 * 24 * 60 * 60) * 1000)
        query = (
            session.query(ArticleRow)
            .filter(ArticleRow.published_at_epoch_millis >= cutoff_ms)
            .order_by(desc(ArticleRow.published_at_epoch_millis))
        )
        rows = _apply_filters(query, hidden, blocked_publishers, blocked_keywords)

        start_index = 0
        if cursor:
            for index, row in enumerate(rows):
                if row.id == cursor:
                    start_index = index + 1
                    break

        page = rows[start_index : start_index + pageSize]
        next_cursor = page[-1].id if len(page) == pageSize and start_index + pageSize < len(rows) else None

        return FeedResponse(
            articles=[_row_to_dto(row) for row in page],
            nextCursor=next_cursor,
            generatedAtEpochMillis=int(time.time() * 1000),
        )


@app.get("/v1/search", response_model=FeedResponse)
def search(
    q: str = Query(min_length=1),
    cursor: Optional[str] = None,
    pageSize: int = Query(default=30, ge=1, le=100),
    hiddenCategories: str = Query(default=""),
    blockedPublisherIds: str = Query(default=""),
):
    hidden = {value for value in hiddenCategories.split(",") if value}
    blocked_publishers = {value for value in blockedPublisherIds.split(",") if value}
    needle = f"%{q.strip()}%"

    with SessionLocal() as session:
        query = (
            session.query(ArticleRow)
            .filter(
                or_(
                    ArticleRow.headline.ilike(needle),
                    ArticleRow.summary.ilike(needle),
                    ArticleRow.publisher_name.ilike(needle),
                )
            )
            .order_by(desc(ArticleRow.published_at_epoch_millis))
        )
        rows = _apply_filters(query, hidden, blocked_publishers, set())

        start_index = 0
        if cursor:
            for index, row in enumerate(rows):
                if row.id == cursor:
                    start_index = index + 1
                    break

        page = rows[start_index : start_index + pageSize]
        next_cursor = page[-1].id if len(page) == pageSize and start_index + pageSize < len(rows) else None

        return FeedResponse(
            articles=[_row_to_dto(row) for row in page],
            nextCursor=next_cursor,
            generatedAtEpochMillis=int(time.time() * 1000),
        )


@app.get("/v1/articles/{article_id}/image")
def article_image(article_id: str):
    with SessionLocal() as session:
        row = session.get(ArticleRow, article_id)
        if row is None:
            raise HTTPException(status_code=404, detail="Article not found")

        with httpx.Client(timeout=20.0, follow_redirects=True) as client:
            image_url = resolve_article_image_url(session, client, row)
            if not image_url:
                raise HTTPException(status_code=404, detail="No image available")

            try:
                image_response = client.get(
                    image_url,
                    headers={
                        "User-Agent": OG_USER_AGENT,
                        "Accept": "image/*,*/*;q=0.8",
                        "Referer": row.original_url,
                    },
                    timeout=15.0,
                )
                image_response.raise_for_status()
                content_type = image_response.headers.get("content-type", "image/jpeg")
                return Response(
                    content=image_response.content,
                    media_type=content_type,
                    headers={"Cache-Control": "public, max-age=86400"},
                )
            except Exception:
                return RedirectResponse(url=image_url, status_code=302)


@app.post("/v1/sync", response_model=UserStateSyncResponse)
def sync_user_state(request: UserStateSyncRequest):
    # V1: acknowledge client preferences; cross-device sync comes later.
    return UserStateSyncResponse(
        accepted=True,
        serverTimeEpochMillis=int(time.time() * 1000),
    )
