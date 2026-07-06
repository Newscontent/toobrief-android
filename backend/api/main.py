import logging
import os
import random
import threading
import time
from collections import defaultdict, deque
from typing import Optional

import httpx
from apscheduler.schedulers.background import BackgroundScheduler
from fastapi import Depends, FastAPI, HTTPException, Query, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse, RedirectResponse, Response
from pydantic import BaseModel
from sqlalchemy import desc, func, or_, text
from starlette.middleware.base import BaseHTTPMiddleware

from ingest import (
    OG_USER_AGENT,
    ingest_all_feeds,
    resolve_article_image_url,
)
from ingest_status import INGEST_STATUS
from models import ArticleRow, create_session_factory

LOG_LEVEL = os.getenv("LOG_LEVEL", "INFO").upper()
logging.basicConfig(
    level=getattr(logging, LOG_LEVEL, logging.INFO),
    format="%(asctime)s %(levelname)s [%(name)s] %(message)s",
)
logger = logging.getLogger("trusted_news")

DATABASE_URL = os.getenv(
    "DATABASE_URL",
    "postgresql://news:news@postgres:5432/trusted_news",
)
API_KEY = os.getenv("API_KEY", "").strip()
ALLOWED_ORIGINS = [
    origin.strip()
    for origin in os.getenv("ALLOWED_ORIGINS", "*").split(",")
    if origin.strip()
]
RATE_LIMIT_PER_MINUTE = max(1, int(os.getenv("RATE_LIMIT_PER_MINUTE", "120")))
FEED_MAX_ARTICLES_PER_PUBLISHER = max(
    1, int(os.getenv("FEED_MAX_ARTICLES_PER_PUBLISHER", "2"))
)

SessionLocal = create_session_factory(DATABASE_URL)

app = FastAPI(title="Trusted News API", version="1.0.0")

_rate_buckets: dict[str, list[float]] = defaultdict(list)


class RateLimitMiddleware(BaseHTTPMiddleware):
    async def dispatch(self, request: Request, call_next):
        if request.url.path == "/health":
            return await call_next(request)

        client_ip = request.client.host if request.client else "unknown"
        now = time.time()
        window_start = now - 60.0
        bucket = _rate_buckets[client_ip]
        bucket[:] = [stamp for stamp in bucket if stamp >= window_start]
        if len(bucket) >= RATE_LIMIT_PER_MINUTE:
            logger.warning(
                "Rate limit exceeded for %s on %s", client_ip, request.url.path
            )
            return JSONResponse(
                status_code=429,
                content={"detail": "Rate limit exceeded. Try again shortly."},
            )
        bucket.append(now)
        return await call_next(request)


class RequestLogMiddleware(BaseHTTPMiddleware):
    async def dispatch(self, request: Request, call_next):
        started = time.time()
        response = await call_next(request)
        elapsed_ms = int((time.time() - started) * 1000)
        logger.info(
            "%s %s -> %s (%sms)",
            request.method,
            request.url.path,
            response.status_code,
            elapsed_ms,
        )
        return response


app.add_middleware(RequestLogMiddleware)
app.add_middleware(RateLimitMiddleware)
app.add_middleware(
    CORSMiddleware,
    allow_origins=ALLOWED_ORIGINS if ALLOWED_ORIGINS != ["*"] else ["*"],
    allow_methods=["GET", "POST"],
    allow_headers=["*"],
)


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
    videoUrl: Optional[str] = None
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
        videoUrl=getattr(row, "video_url", None),
        license=row.license,
        language=getattr(row, "language", None) or "en",
        region=getattr(row, "region", None) or "global",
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


def _mix_publisher_diverse(
    rows: list[ArticleRow],
    limit: int,
    max_per_publisher: int,
) -> list[ArticleRow]:
    """Round-robin across publishers so one fast source cannot dominate the feed."""
    if not rows or max_per_publisher <= 0:
        return rows[:limit]

    queues: dict[str, deque[ArticleRow]] = defaultdict(deque)
    for row in rows:
        queues[row.publisher_id].append(row)

    publisher_order = sorted(
        queues.keys(),
        key=lambda publisher_id: queues[publisher_id][0].published_at_epoch_millis,
        reverse=True,
    )
    counts: dict[str, int] = defaultdict(int)
    mixed: list[ArticleRow] = []

    while len(mixed) < limit:
        picked = False
        for publisher_id in publisher_order:
            if len(mixed) >= limit:
                break
            if counts[publisher_id] >= max_per_publisher:
                continue
            queue = queues[publisher_id]
            if queue:
                mixed.append(queue.popleft())
                counts[publisher_id] += 1
                picked = True
        if not picked:
            break

    if len(mixed) < limit:
        seen = {row.id for row in mixed}
        for row in rows:
            if len(mixed) >= limit:
                break
            if row.id not in seen:
                mixed.append(row)
                seen.add(row.id)

    return mixed


def _paginate_rows(
    rows: list[ArticleRow],
    cursor: Optional[str],
    page_size: int,
) -> tuple[list[ArticleRow], Optional[str]]:
    start_index = 0
    if cursor:
        for index, row in enumerate(rows):
            if row.id == cursor:
                start_index = index + 1
                break

    page = rows[start_index : start_index + page_size]
    next_cursor = (
        page[-1].id
        if len(page) == page_size and start_index + page_size < len(rows)
        else None
    )
    return page, next_cursor


def _verify_api_key(request: Request) -> None:
    if not API_KEY:
        return
    provided = request.headers.get("X-API-Key", "").strip()
    if provided != API_KEY:
        raise HTTPException(status_code=401, detail="Invalid or missing API key")


def require_api_key(request: Request) -> None:
    _verify_api_key(request)


@app.on_event("startup")
def startup() -> None:
    logger.info("Starting Trusted News API")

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

    def run_initial_ingest() -> None:
        try:
            with SessionLocal() as session:
                ingest_all_feeds(session)
        except Exception:
            logger.exception("Initial background ingest failed")

    threading.Thread(
        target=run_initial_ingest,
        name="initial-ingest",
        daemon=True,
    ).start()
    logger.info("Initial ingest running in background")


def _scheduled_ingest() -> None:
    try:
        with SessionLocal() as session:
            ingest_all_feeds(session)
    except Exception:
        logger.exception("Scheduled ingest failed")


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
            latest_article_ms = session.query(
                func.max(ArticleRow.published_at_epoch_millis)
            ).scalar()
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
        if language:
            query = query.filter(ArticleRow.language == language)
        if region:
            query = query.filter(ArticleRow.region.in_([region, "global"]))
        rows = _apply_filters(query, hidden, blocked_publishers, blocked_keywords)
        mixed_rows = _mix_publisher_diverse(
            rows,
            limit=len(rows),
            max_per_publisher=FEED_MAX_ARTICLES_PER_PUBLISHER,
        )
        if len(mixed_rows) > 1:
            random.shuffle(mixed_rows)
        page, next_cursor = _paginate_rows(mixed_rows, cursor, pageSize)

        return FeedResponse(
            articles=[_row_to_dto(row) for row in page],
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
        if language:
            query = query.filter(ArticleRow.language == language)
        if region:
            query = query.filter(ArticleRow.region.in_([region, "global"]))
        rows = _apply_filters(query, hidden, blocked_publishers, set())
        page, next_cursor = _paginate_rows(rows, cursor, pageSize)

        return FeedResponse(
            articles=[_row_to_dto(row) for row in page],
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
def sync_user_state(request: UserStateSyncRequest, _: None = Depends(require_api_key)):
    return UserStateSyncResponse(
        accepted=True,
        serverTimeEpochMillis=int(time.time() * 1000),
    )
