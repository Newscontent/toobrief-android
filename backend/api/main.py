import logging
import os
import time
from typing import Optional

import httpx
from apscheduler.schedulers.background import BackgroundScheduler
from fastapi import Depends, FastAPI, HTTPException, Query, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse, RedirectResponse, Response
from pydantic import BaseModel
from sqlalchemy import create_engine, desc, func, or_, text
from sqlalchemy.orm import sessionmaker

from ingest import (
    OG_USER_AGENT,
    ingest_all_feeds,
    resolve_article_image_url,
)
from ingest_status import INGEST_STATUS
from models import ArticleRow, Base
from security import RateLimitMiddleware, RequestLogMiddleware, allowed_origins, configure_logging

# ---------------------------------------------------------------------------
# Logging
# ---------------------------------------------------------------------------
configure_logging()
logger = logging.getLogger("trusted_news")

# ---------------------------------------------------------------------------
# Config
# ---------------------------------------------------------------------------
DATABASE_URL = os.getenv(
    "DATABASE_URL",
    "postgresql://news:news@postgres:5432/trusted_news",
)
API_KEY = os.getenv("API_KEY", "").strip()
RATE_LIMIT_PER_MINUTE = max(1, int(os.getenv("RATE_LIMIT_PER_MINUTE", "120")))

# ---------------------------------------------------------------------------
# Database — with explicit pool sizing
# ---------------------------------------------------------------------------
engine = create_engine(
    DATABASE_URL,
    pool_pre_ping=True,
    pool_size=10,
    max_overflow=20,
    pool_timeout=30,
)
Base.metadata.create_all(engine)

SessionLocal = sessionmaker(bind=engine, autoflush=False, autocommit=False)


def get_db():
    db = SessionLocal()
    try:
        yield db
    finally:
        db.close()


# ---------------------------------------------------------------------------
# FastAPI app + middleware (security.py owns rate limiting — no duplicates)
# ---------------------------------------------------------------------------
app = FastAPI(title="Trusted News API", version="1.0.0")

app.add_middleware(RequestLogMiddleware)
app.add_middleware(RateLimitMiddleware, limit_per_minute=RATE_LIMIT_PER_MINUTE)
app.add_middleware(
    CORSMiddleware,
    allow_origins=allowed_origins(),
    allow_methods=["GET", "POST"],
    allow_headers=["*"],
)


# ---------------------------------------------------------------------------
# Auth
# ---------------------------------------------------------------------------
def _verify_api_key(request: Request) -> None:
    if not API_KEY:
        return
    provided = request.headers.get("X-API-Key", "").strip()
    if provided != API_KEY:
        raise HTTPException(status_code=401, detail="Invalid or missing API key")


def require_api_key(request: Request) -> None:
    _verify_api_key(request)


# ---------------------------------------------------------------------------
# DTOs
# ---------------------------------------------------------------------------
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
    language: str = "en"
    region: str = "global"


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
    language: str = "en"
    region: str = "global"
    themeMode: str = "System"
    textSize: str = "Default"


class UserStateSyncResponse(BaseModel):
    accepted: bool
    serverTimeEpochMillis: int


# ---------------------------------------------------------------------------
# Helpers
# ---------------------------------------------------------------------------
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
        language=getattr(row, "language", None) or "en",
        region=getattr(row, "region", None) or "global",
    )


def _parse_cursor(cursor: Optional[str]) -> Optional[tuple[int, str]]:
    """
    Cursor format: "<published_at_epoch_millis>_<article_id>"
    Returns (published_at_ms, id) or None if invalid.
    """
    if not cursor:
        return None
    try:
        ts_str, article_id = cursor.split("_", 1)
        return int(ts_str), article_id
    except (ValueError, AttributeError):
        return None


def _build_cursor(row: ArticleRow) -> str:
    return f"{row.published_at_epoch_millis}_{row.id}"


def _keyword_filter(rows: list[ArticleRow], blocked_keywords: set[str]) -> list[ArticleRow]:
    """Client-side keyword filtering (can't efficiently do this in SQL)."""
    if not blocked_keywords:
        return rows
    result = []
    for row in rows:
        haystack = f"{row.headline} {row.summary}".lower()
        if any(kw.lower() in haystack for kw in blocked_keywords):
            continue
        result.append(row)
    return result


# ---------------------------------------------------------------------------
# Startup / scheduler
# ---------------------------------------------------------------------------
@app.on_event("startup")
def startup() -> None:
    logger.info("Starting Trusted News API")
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
    logger.info("Background ingest scheduler started")


def _scheduled_ingest() -> None:
    try:
        with SessionLocal() as session:
            ingest_all_feeds(session)
    except Exception:
        logger.exception("Scheduled ingest failed")


# ---------------------------------------------------------------------------
# Endpoints
# ---------------------------------------------------------------------------
@app.get("/health")
def health():
    now_ms = int(time.time() * 1000)
    db_ok = False
    article_count = 0
    latest_article_ms: Optional[int] = None
    db_error: Optional[str] = None

    try:
        with SessionLocal() as session:
            session.execute(text("SELECT 1"))
            article_count = session.query(func.count(ArticleRow.id)).scalar() or 0
            latest_article_ms = session.query(func.max(ArticleRow.published_at_epoch_millis)).scalar()
            db_ok = True
    except Exception as exc:
        db_error = str(exc)
        logger.exception("Health check database probe failed")

    status = "ok" if db_ok else "degraded"
    body = {
        "status": status,
        "time": now_ms,
        "database": {
            "ok": db_ok,
            "articleCount": article_count,
            "latestArticleEpochMillis": latest_article_ms,
            "error": db_error,
        },
        "ingest": {
            "lastSuccessEpochMillis": INGEST_STATUS.last_success_epoch_ms,
            "lastInserted": INGEST_STATUS.last_inserted,
            "feedsOk": INGEST_STATUS.last_feeds_ok,
            "feedsFailed": INGEST_STATUS.last_feeds_failed,
            "lastError": INGEST_STATUS.last_error,
        },
    }
    return JSONResponse(status_code=200 if db_ok else 503, content=body)


@app.get("/v1/feed", response_model=FeedResponse)
def get_feed(
    request: Request,
    cursor: Optional[str] = None,
    pageSize: int = Query(default=30, ge=1, le=100),
    hiddenCategories: str = Query(default=""),
    blockedPublisherIds: str = Query(default=""),
    blockedKeywords: str = Query(default=""),
    language: str = Query(default=""),
    region: str = Query(default=""),
    _: None = Depends(require_api_key),
):
    hidden = {v for v in hiddenCategories.split(",") if v}
    blocked_publishers = {v for v in blockedPublisherIds.split(",") if v}
    blocked_kws = {v for v in blockedKeywords.split(",") if v}

    cutoff_ms = int((time.time() - 30 * 24 * 60 * 60) * 1000)

    with SessionLocal() as session:
        query_obj = (
            session.query(ArticleRow)
            .filter(ArticleRow.published_at_epoch_millis >= cutoff_ms)
        )

        # Category + publisher filters — pure SQL
        if hidden:
            query_obj = query_obj.filter(~ArticleRow.category.in_(hidden))
        if blocked_publishers:
            query_obj = query_obj.filter(~ArticleRow.publisher_id.in_(blocked_publishers))
        if language:
            query_obj = query_obj.filter(ArticleRow.language == language)
        if region:
            query_obj = query_obj.filter(ArticleRow.region.in_([region, "global"]))

        # Keyset pagination: cursor = "<published_at_ms>_<id>"
        parsed = _parse_cursor(cursor)
        if parsed:
            cursor_ts, cursor_id = parsed
            query_obj = query_obj.filter(
                (ArticleRow.published_at_epoch_millis < cursor_ts)
                | (
                    (ArticleRow.published_at_epoch_millis == cursor_ts)
                    & (ArticleRow.id < cursor_id)
                )
            )

        # Fetch pageSize+1 to know if there's a next page; over-fetch for kw filter
        fetch_limit = (pageSize + 1) * (3 if blocked_kws else 1)
        rows = (
            query_obj
            .order_by(
                desc(ArticleRow.published_at_epoch_millis),
                desc(ArticleRow.id),
            )
            .limit(fetch_limit)
            .all()
        )

        # Keyword filtering in Python (can't do ILIKE efficiently per-word in SQLAlchemy)
        rows = _keyword_filter(rows, blocked_kws)

        page = rows[:pageSize]
        has_more = len(rows) > pageSize
        next_cursor = _build_cursor(page[-1]) if has_more and page else None

        return FeedResponse(
            articles=[_row_to_dto(r) for r in page],
            nextCursor=next_cursor,
            generatedAtEpochMillis=int(time.time() * 1000),
        )


@app.get("/v1/search", response_model=FeedResponse)
def search(
    request: Request,
    q: str = Query(min_length=1),
    cursor: Optional[str] = None,
    pageSize: int = Query(default=30, ge=1, le=100),
    hiddenCategories: str = Query(default=""),
    blockedPublisherIds: str = Query(default=""),
    language: str = Query(default=""),
    region: str = Query(default=""),
    _: None = Depends(require_api_key),
):
    hidden = {v for v in hiddenCategories.split(",") if v}
    blocked_publishers = {v for v in blockedPublisherIds.split(",") if v}
    needle = f"%{q.strip()}%"

    with SessionLocal() as session:
        query_obj = session.query(ArticleRow).filter(
            or_(
                ArticleRow.headline.ilike(needle),
                ArticleRow.summary.ilike(needle),
                ArticleRow.publisher_name.ilike(needle),
            )
        )

        if hidden:
            query_obj = query_obj.filter(~ArticleRow.category.in_(hidden))
        if blocked_publishers:
            query_obj = query_obj.filter(~ArticleRow.publisher_id.in_(blocked_publishers))
        if language:
            query_obj = query_obj.filter(ArticleRow.language == language)
        if region:
            query_obj = query_obj.filter(ArticleRow.region.in_([region, "global"]))

        parsed = _parse_cursor(cursor)
        if parsed:
            cursor_ts, cursor_id = parsed
            query_obj = query_obj.filter(
                (ArticleRow.published_at_epoch_millis < cursor_ts)
                | (
                    (ArticleRow.published_at_epoch_millis == cursor_ts)
                    & (ArticleRow.id < cursor_id)
                )
            )

        rows = (
            query_obj
            .order_by(
                desc(ArticleRow.published_at_epoch_millis),
                desc(ArticleRow.id),
            )
            .limit(pageSize + 1)
            .all()
        )

        page = rows[:pageSize]
        has_more = len(rows) > pageSize
        next_cursor = _build_cursor(page[-1]) if has_more and page else None

        return FeedResponse(
            articles=[_row_to_dto(r) for r in page],
            nextCursor=next_cursor,
            generatedAtEpochMillis=int(time.time() * 1000),
        )


@app.get("/v1/articles/{article_id}/image")
def article_image(article_id: str, _: None = Depends(require_api_key)):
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
def sync_user_state(body: UserStateSyncRequest, _: None = Depends(require_api_key)):
    return UserStateSyncResponse(
        accepted=True,
        serverTimeEpochMillis=int(time.time() * 1000),
    )
