import logging
import os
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
from analytics_service import (
    source_trust_scores,
    trending_by_cluster,
    user_interest_by_device,
)
from ingest_status import load_ingest_status
from models import (
    AdminActionRow,
    ArticleRow,
    DeviceTokenRow,
    UserEventRow,
    create_session_factory,
    now_ms,
)
from feed_cache import cache_key, get_cached, set_cached
from ranking_service import sort_articles_for_feed
from source_service import sync_sources_from_config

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
ADMIN_API_KEY = os.getenv("ADMIN_API_KEY", API_KEY).strip()
USE_CELERY_INGEST = os.getenv("USE_CELERY_INGEST", "true").lower() in {
    "1",
    "true",
    "yes",
}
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


class EventRequest(BaseModel):
    articleId: str
    deviceId: str = "anonymous"
    metadata: dict = {}


class EventResponse(BaseModel):
    accepted: bool
    serverTimeEpochMillis: int


class AdminArticleAction(BaseModel):
    note: str = ""


class AdminNotificationRequest(BaseModel):
    title: str
    body: str
    articleId: Optional[str] = None
    topic: str = "breaking"


class DeviceRegisterRequest(BaseModel):
    deviceId: str
    fcmToken: str
    platform: str = "android"


class PendingArticleDto(BaseModel):
    id: str
    headline: str
    summary: str
    publisherName: str
    category: str
    publishedAtEpochMillis: int
    publishStatus: str
    reasons: list[str] = []


class PendingArticlesResponse(BaseModel):
    articles: list[PendingArticleDto]
    total: int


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


def _apply_filters(
    query_or_rows,
    hidden_categories: set[str],
    blocked_publishers: set[str],
    blocked_keywords: set[str],
):
    rows = query_or_rows.all() if hasattr(query_or_rows, "all") else list(query_or_rows)
    if hidden_categories:
        rows = [row for row in rows if row.category not in hidden_categories]
    if blocked_publishers:
        rows = [row for row in rows if row.publisher_id not in blocked_publishers]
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


def require_admin_key(request: Request) -> None:
    if not ADMIN_API_KEY:
        return
    provided = request.headers.get("X-API-Key", "").strip()
    if provided != ADMIN_API_KEY:
        raise HTTPException(status_code=401, detail="Invalid or missing admin API key")


@app.on_event("startup")
def startup() -> None:
    sentry_dsn = os.getenv("SENTRY_DSN", "").strip()
    if sentry_dsn:
        try:
            import sentry_sdk
            from sentry_sdk.integrations.fastapi import FastApiIntegration

            sentry_sdk.init(dsn=sentry_dsn, integrations=[FastApiIntegration()])
            logger.info("Sentry initialized")
        except Exception as exc:
            logger.warning("Sentry init failed: %s", exc)

    logger.info("Starting Trusted News API")
    with SessionLocal() as session:
        sync_sources_from_config(session)

    if USE_CELERY_INGEST:
        logger.info("Ingest delegated to Celery (USE_CELERY_INGEST=true)")
    else:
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
    ingest_status = load_ingest_status()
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
            "lastSuccessEpochMillis": ingest_status.last_success_epoch_ms,
            "lastInserted": ingest_status.last_inserted,
            "feedsOk": ingest_status.last_feeds_ok,
            "feedsFailed": ingest_status.last_feeds_failed,
            "lastError": ingest_status.last_error,
        },
    }
    return JSONResponse(status_code=200 if db_ok else 503, content=body)


def _build_feed_response(
    *,
    cursor: Optional[str],
    page_size: int,
    hidden_categories: str,
    blocked_publisher_ids: str,
    blocked_keywords: str,
    language: str,
    region: str,
    category: str,
    local: bool,
    device_id: str = "",
) -> FeedResponse:
    cache_id = cache_key(
        "feed",
        cursor=cursor or "",
        pageSize=str(page_size),
        hiddenCategories=hidden_categories,
        blockedPublisherIds=blocked_publisher_ids,
        blockedKeywords=blocked_keywords,
        language=language,
        region=region,
        category=category,
        local=str(local),
        deviceId=device_id or "anonymous",
    )
    cached = get_cached(cache_id)
    if cached is not None:
        return FeedResponse(**cached)

    hidden = {value for value in hidden_categories.split(",") if value}
    blocked_publishers = {value for value in blocked_publisher_ids.split(",") if value}
    blocked_kw = {value for value in blocked_keywords.split(",") if value}

    with SessionLocal() as session:
        cutoff_ms = int((time.time() - 30 * 24 * 60 * 60) * 1000)
        query = (
            session.query(ArticleRow)
            .filter(ArticleRow.published_at_epoch_millis >= cutoff_ms)
            .filter(ArticleRow.publish_status == "published")
        )
        if language:
            query = query.filter(ArticleRow.language == language)
        if region or local:
            target_region = region or "in"
            query = query.filter(ArticleRow.region.in_([target_region, "global"]))
        if category:
            query = query.filter(ArticleRow.category == category)
        rows = query.order_by(
            desc(ArticleRow.rank_score), desc(ArticleRow.published_at_epoch_millis)
        ).all()
        rows = _apply_filters(rows, hidden, blocked_publishers, blocked_kw)
        interests = user_interest_by_device(session, device_id)
        trending = trending_by_cluster(session)
        trust_scores = source_trust_scores(session)
        rows = sort_articles_for_feed(
            rows,
            user_interest_by_category=interests,
            trending_by_cluster=trending,
            source_trust_by_id=trust_scores,
            user_region=region or ("in" if local else ""),
        )
        mixed_rows = _mix_publisher_diverse(
            rows,
            limit=len(rows),
            max_per_publisher=FEED_MAX_ARTICLES_PER_PUBLISHER,
        )
        page, next_cursor = _paginate_rows(mixed_rows, cursor, page_size)

        response = FeedResponse(
            articles=[_row_to_dto(row) for row in page],
            nextCursor=next_cursor,
            generatedAtEpochMillis=int(time.time() * 1000),
        )
        set_cached(cache_id, response.model_dump())
        return response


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
    category: str = Query(default=""),
    local: bool = Query(default=False),
    deviceId: str = Query(default=""),
    _: None = Depends(require_api_key),
):
    return _build_feed_response(
        cursor=cursor,
        page_size=pageSize,
        hidden_categories=hiddenCategories,
        blocked_publisher_ids=blockedPublisherIds,
        blocked_keywords=blockedKeywords,
        language=language,
        region=region,
        category=category,
        local=local,
        device_id=deviceId,
    )


@app.get("/api/v1/feed", response_model=FeedResponse)
def get_feed_api_alias(
    cursor: Optional[str] = None,
    pageSize: int = Query(default=30, ge=1, le=100),
    hiddenCategories: str = Query(default=""),
    blockedPublisherIds: str = Query(default=""),
    blockedKeywords: str = Query(default=""),
    language: str = Query(default=""),
    region: str = Query(default=""),
    category: str = Query(default=""),
    local: bool = Query(default=False),
    deviceId: str = Query(default=""),
    _: None = Depends(require_api_key),
):
    return _build_feed_response(
        cursor=cursor,
        page_size=pageSize,
        hidden_categories=hiddenCategories,
        blocked_publisher_ids=blockedPublisherIds,
        blocked_keywords=blockedKeywords,
        language=language,
        region=region,
        category=category,
        local=local,
        device_id=deviceId,
    )


@app.get("/api/v1/feed/local", response_model=FeedResponse)
def get_local_feed(
    cursor: Optional[str] = None,
    pageSize: int = Query(default=30, ge=1, le=100),
    hiddenCategories: str = Query(default=""),
    blockedPublisherIds: str = Query(default=""),
    blockedKeywords: str = Query(default=""),
    language: str = Query(default=""),
    region: str = Query(default="in"),
    deviceId: str = Query(default=""),
    _: None = Depends(require_api_key),
):
    return _build_feed_response(
        cursor=cursor,
        page_size=pageSize,
        hidden_categories=hiddenCategories,
        blocked_publisher_ids=blockedPublisherIds,
        blocked_keywords=blockedKeywords,
        language=language,
        region=region,
        category="",
        local=True,
        device_id=deviceId,
    )


@app.get("/api/v1/feed/category/{category_name}", response_model=FeedResponse)
def get_category_feed(
    category_name: str,
    cursor: Optional[str] = None,
    pageSize: int = Query(default=30, ge=1, le=100),
    hiddenCategories: str = Query(default=""),
    blockedPublisherIds: str = Query(default=""),
    blockedKeywords: str = Query(default=""),
    language: str = Query(default=""),
    region: str = Query(default=""),
    deviceId: str = Query(default=""),
    _: None = Depends(require_api_key),
):
    return _build_feed_response(
        cursor=cursor,
        page_size=pageSize,
        hidden_categories=hiddenCategories,
        blocked_publisher_ids=blockedPublisherIds,
        blocked_keywords=blockedKeywords,
        language=language,
        region=region,
        category=category_name,
        local=False,
        device_id=deviceId,
    )


@app.get("/v1/search", response_model=FeedResponse)
def search(
    q: str = Query(min_length=1),
    cursor: Optional[str] = None,
    pageSize: int = Query(default=30, ge=1, le=100),
    hiddenCategories: str = Query(default=""),
    blockedPublisherIds: str = Query(default=""),
    language: str = Query(default=""),
    region: str = Query(default=""),
    _: None = Depends(require_api_key),
):
    return _search_articles(
        q=q,
        cursor=cursor,
        page_size=pageSize,
        hidden_categories=hiddenCategories,
        blocked_publisher_ids=blockedPublisherIds,
        language=language,
        region=region,
    )


def _search_articles(
    *,
    q: str,
    cursor: Optional[str],
    page_size: int,
    hidden_categories: str,
    blocked_publisher_ids: str,
    language: str,
    region: str,
) -> FeedResponse:
    hidden = {value for value in hidden_categories.split(",") if value}
    blocked_publishers = {value for value in blocked_publisher_ids.split(",") if value}
    needle = q.strip()

    with SessionLocal() as session:
        fts_query = (
            session.query(ArticleRow)
            .filter(ArticleRow.publish_status == "published")
            .filter(
                text(
                    "search_vector @@ plainto_tsquery('english', :query)"
                ).bindparams(query=needle)
            )
            .order_by(desc(ArticleRow.rank_score), desc(ArticleRow.published_at_epoch_millis))
        )
        try:
            rows = fts_query.all()
        except Exception:
            like_needle = f"%{needle}%"
            rows = (
                session.query(ArticleRow)
                .filter(ArticleRow.publish_status == "published")
                .filter(
                    or_(
                        ArticleRow.headline.ilike(like_needle),
                        ArticleRow.summary.ilike(like_needle),
                        ArticleRow.publisher_name.ilike(like_needle),
                    )
                )
                .order_by(desc(ArticleRow.published_at_epoch_millis))
                .all()
            )
        if language:
            rows = [row for row in rows if row.language == language]
        if region:
            rows = [row for row in rows if row.region in {region, "global"}]
        rows = _apply_filters(rows, hidden, blocked_publishers, set())
        trending = trending_by_cluster(session)
        trust_scores = source_trust_scores(session)
        rows = sort_articles_for_feed(
            rows,
            trending_by_cluster=trending,
            source_trust_by_id=trust_scores,
            user_region=region,
        )
        page, next_cursor = _paginate_rows(rows, cursor, page_size)

        return FeedResponse(
            articles=[_row_to_dto(row) for row in page],
            nextCursor=next_cursor,
            generatedAtEpochMillis=int(time.time() * 1000),
        )


@app.get("/api/v1/search", response_model=FeedResponse)
def search_api_alias(
    q: str = Query(min_length=1),
    cursor: Optional[str] = None,
    pageSize: int = Query(default=30, ge=1, le=100),
    hiddenCategories: str = Query(default=""),
    blockedPublisherIds: str = Query(default=""),
    language: str = Query(default=""),
    region: str = Query(default=""),
    _: None = Depends(require_api_key),
):
    return _search_articles(
        q=q,
        cursor=cursor,
        page_size=pageSize,
        hidden_categories=hiddenCategories,
        blocked_publisher_ids=blockedPublisherIds,
        language=language,
        region=region,
    )


@app.get("/api/v1/articles/{article_id}", response_model=ArticleDto)
def get_article(article_id: str, _: None = Depends(require_api_key)):
    with SessionLocal() as session:
        row = session.get(ArticleRow, article_id)
        if row is None or row.publish_status != "published":
            raise HTTPException(status_code=404, detail="Article not found")
        return _row_to_dto(row)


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


def _record_event(event_type: str, payload: EventRequest) -> EventResponse:
    with SessionLocal() as session:
        session.add(
            UserEventRow(
                device_id=payload.deviceId,
                article_id=payload.articleId,
                event_type=event_type,
                metadata_json=str(payload.metadata),
                recorded_at_epoch_millis=now_ms(),
            )
        )
        session.commit()
    return EventResponse(accepted=True, serverTimeEpochMillis=now_ms())


@app.post("/api/v1/events/view", response_model=EventResponse)
def record_view(payload: EventRequest, _: None = Depends(require_api_key)):
    return _record_event("view", payload)


@app.post("/api/v1/events/share", response_model=EventResponse)
def record_share(payload: EventRequest, _: None = Depends(require_api_key)):
    return _record_event("share", payload)


@app.post("/api/v1/events/bookmark", response_model=EventResponse)
def record_bookmark(payload: EventRequest, _: None = Depends(require_api_key)):
    return _record_event("bookmark", payload)


@app.post("/api/v1/events/hide", response_model=EventResponse)
def record_hide(payload: EventRequest, _: None = Depends(require_api_key)):
    return _record_event("hide", payload)


def _admin_update_article(
    article_id: str,
    *,
    action: str,
    publish_status: Optional[str] = None,
    editor_boost: Optional[float] = None,
    actor: str = "admin",
    note: str = "",
) -> dict:
    with SessionLocal() as session:
        row = session.get(ArticleRow, article_id)
        if row is None:
            raise HTTPException(status_code=404, detail="Article not found")
        if publish_status is not None:
            row.publish_status = publish_status
        if editor_boost is not None:
            row.editor_boost = editor_boost
        session.add(
            AdminActionRow(
                article_id=article_id,
                action=action,
                actor=actor,
                note=note,
                recorded_at_epoch_millis=now_ms(),
            )
        )
        session.commit()
    from feed_cache import invalidate_feed_cache

    invalidate_feed_cache()
    return {"accepted": True, "articleId": article_id, "action": action}


@app.post("/api/v1/admin/articles/{article_id}/approve")
def admin_approve_article(
    article_id: str,
    body: AdminArticleAction,
    _: None = Depends(require_admin_key),
):
    return _admin_update_article(
        article_id,
        action="approve",
        publish_status="published",
        note=body.note,
    )


@app.post("/api/v1/admin/articles/{article_id}/reject")
def admin_reject_article(
    article_id: str,
    body: AdminArticleAction,
    _: None = Depends(require_admin_key),
):
    return _admin_update_article(
        article_id,
        action="reject",
        publish_status="rejected",
        note=body.note,
    )


@app.post("/api/v1/admin/articles/{article_id}/boost")
def admin_boost_article(
    article_id: str,
    body: AdminArticleAction,
    _: None = Depends(require_admin_key),
):
    return _admin_update_article(
        article_id,
        action="boost",
        editor_boost=5.0,
        note=body.note,
    )


@app.post("/api/v1/admin/notifications/send")
def admin_send_notification(
    body: AdminNotificationRequest,
    _: None = Depends(require_admin_key),
):
    from notification_service import queue_notification, send_fcm_to_topic

    sent = False
    with SessionLocal() as session:
        row = queue_notification(
            session,
            title=body.title,
            body=body.body,
            article_id=body.articleId,
        )
        sent = send_fcm_to_topic(
            body.topic,
            body.title,
            body.body,
            {"articleId": body.articleId or ""},
        )
        if sent:
            row.sent = True
            session.commit()
    return {"accepted": True, "sent": sent}


@app.get("/api/v1/admin/articles/pending", response_model=PendingArticlesResponse)
def admin_pending_articles(
    limit: int = Query(default=50, ge=1, le=200),
    _: None = Depends(require_admin_key),
):
    with SessionLocal() as session:
        rows = (
            session.query(ArticleRow)
            .filter(ArticleRow.publish_status == "pending_review")
            .order_by(desc(ArticleRow.published_at_epoch_millis))
            .limit(limit)
            .all()
        )
        article_ids = [row.id for row in rows]
        actions = (
            session.query(AdminActionRow)
            .filter(AdminActionRow.article_id.in_(article_ids))
            .filter(AdminActionRow.action == "queued_review")
            .order_by(desc(AdminActionRow.recorded_at_epoch_millis))
            .all()
            if article_ids
            else []
        )
        reasons_by_article: dict[str, list[str]] = defaultdict(list)
        for action in actions:
            if action.note:
                reasons_by_article[action.article_id].extend(action.note.split(","))

        articles = [
            PendingArticleDto(
                id=row.id,
                headline=row.headline,
                summary=row.summary,
                publisherName=row.publisher_name,
                category=row.category,
                publishedAtEpochMillis=row.published_at_epoch_millis,
                publishStatus=row.publish_status,
                reasons=reasons_by_article.get(row.id, []),
            )
            for row in rows
        ]
        total = (
            session.query(func.count(ArticleRow.id))
            .filter(ArticleRow.publish_status == "pending_review")
            .scalar()
            or 0
        )
        return PendingArticlesResponse(articles=articles, total=total)


@app.post("/api/v1/devices/register")
def register_device(
    body: DeviceRegisterRequest,
    _: None = Depends(require_api_key),
):
    device_id = body.deviceId.strip()
    token = body.fcmToken.strip()
    if not device_id or not token:
        raise HTTPException(status_code=400, detail="deviceId and fcmToken are required")

    with SessionLocal() as session:
        existing = (
            session.query(DeviceTokenRow)
            .filter(DeviceTokenRow.device_id == device_id)
            .first()
        )
        if existing is None:
            session.add(
                DeviceTokenRow(
                    device_id=device_id,
                    fcm_token=token,
                    platform=body.platform,
                    updated_at_epoch_millis=now_ms(),
                )
            )
        else:
            existing.fcm_token = token
            existing.platform = body.platform
            existing.updated_at_epoch_millis = now_ms()
        session.commit()
    return {"accepted": True, "deviceId": device_id}
