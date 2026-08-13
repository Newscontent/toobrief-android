import logging
import os
import threading
import time
from collections import defaultdict, deque
from pathlib import Path
from typing import Optional

import httpx
from apscheduler.schedulers.background import BackgroundScheduler
from fastapi import Depends, FastAPI, HTTPException, Query, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import FileResponse, JSONResponse, RedirectResponse, Response
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel
from sqlalchemy import desc, func, or_, text
from starlette.middleware.base import BaseHTTPMiddleware

from admin_routes import router as admin_router
from editorial_routes import router as editorial_router
from staff_routes import router as staff_router
from tech_routes import router as tech_router
from tech_admin_routes import router as tech_admin_router

from ingest import OG_USER_AGENT, ingest_all_feeds
from video_processor import (
    local_video_path,
    video_eligible_for_feed,
)
from image_cache import get_cached_image, invalidate_article_image, set_cached_image
from analytics_service import (
    recently_seen_article_ids,
    source_trust_scores,
    topic_affinity_by_device,
    trending_by_cluster,
    user_interest_by_device,
)
from feed_diversity import (
    apply_cluster_dedup,
    apply_topic_diversity,
    demote_seen_articles,
)
from models import (
    ArticleRow,
    DeviceTokenRow,
    UserEventRow,
    create_session_factory,
    now_ms,
    quiz_options_from_json,
    tags_from_json,
    takeaways_from_json,
)
from feed_cache import cache_key, get_cached, invalidate_feed_cache, set_cached
from ranking_service import build_for_you_feed, sort_articles_for_feed
from source_service import sync_sources_from_config
from user_profile_service import favorite_topics_for_device, get_user_profile, upsert_user_profile
from referral_service import (
    attribute_referral,
    complete_referral,
    ensure_referral_schema,
    rewards_for_referrer,
)
from security import (
    api_docs_enabled,
    api_keys_match,
    client_ip,
    cors_allow_credentials,
)
from url_safety import is_safe_outbound_url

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
REQUIRE_API_KEY = os.getenv("REQUIRE_API_KEY", "false").lower() in {
    "1",
    "true",
    "yes",
}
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
] or ["*"]
RATE_LIMIT_PER_MINUTE = max(1, int(os.getenv("RATE_LIMIT_PER_MINUTE", "120")))
FEED_MAX_ARTICLES_PER_PUBLISHER = max(
    1, int(os.getenv("FEED_MAX_ARTICLES_PER_PUBLISHER", "2"))
)
FEED_PAGE_SIZE_DEFAULT = max(
    1, min(100, int(os.getenv("FEED_PAGE_SIZE_DEFAULT", "20")))
)
FEED_DB_TOP_K = max(100, int(os.getenv("FEED_DB_TOP_K", "500")))
VIDEO_AUTOPLAY_ENABLED = os.getenv("VIDEO_AUTOPLAY_ENABLED", "true").lower() in {
    "1",
    "true",
    "yes",
}
_ENABLE_API_DOCS = api_docs_enabled()
_CORS_ALLOW_CREDENTIALS = cors_allow_credentials(ALLOWED_ORIGINS)

SessionLocal = create_session_factory(DATABASE_URL)

app = FastAPI(
    title="EyeNewz API",
    version="1.0.0",
    docs_url="/docs" if _ENABLE_API_DOCS else None,
    redoc_url="/redoc" if _ENABLE_API_DOCS else None,
    openapi_url="/openapi.json" if _ENABLE_API_DOCS else None,
)
app.state.session_factory = SessionLocal

_rate_buckets: dict[str, list[float]] = defaultdict(list)


ADMIN_LOGIN_RATE_LIMIT = max(5, int(os.getenv("ADMIN_LOGIN_RATE_LIMIT", "20")))
_login_rate_buckets: dict[str, list[float]] = defaultdict(list)


class RateLimitMiddleware(BaseHTTPMiddleware):
    async def dispatch(self, request: Request, call_next):
        path = request.url.path
        # Public health + admin SPA assets never share the mobile API bucket.
        if path == "/health" or path.startswith("/admin"):
            return await call_next(request)
        # Admin JSON API is exempt so the ops panel can poll freely.
        if path.startswith("/api/v1/admin/") and not path.startswith(
            "/api/v1/admin/login"
        ):
            return await call_next(request)

        ip = client_ip(request)
        now = time.time()
        window_start = now - 60.0

        # Stricter brute-force guard on login only.
        if path.startswith("/api/v1/admin/login"):
            login_bucket = _login_rate_buckets[ip]
            login_bucket[:] = [stamp for stamp in login_bucket if stamp >= window_start]
            if len(login_bucket) >= ADMIN_LOGIN_RATE_LIMIT:
                logger.warning("Admin login rate limit exceeded for %s", ip)
                return JSONResponse(
                    status_code=429,
                    content={"detail": "Too many login attempts. Try again shortly."},
                )
            login_bucket.append(now)
            return await call_next(request)

        bucket = _rate_buckets[ip]
        bucket[:] = [stamp for stamp in bucket if stamp >= window_start]
        if len(bucket) >= RATE_LIMIT_PER_MINUTE:
            logger.warning(
                "Rate limit exceeded for %s on %s", ip, request.url.path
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
    allow_origins=ALLOWED_ORIGINS,
    allow_methods=["GET", "POST", "PATCH", "PUT", "DELETE"],
    allow_headers=["Authorization", "Content-Type", "X-API-Key"],
    allow_credentials=_CORS_ALLOW_CREDENTIALS,
)

app.include_router(admin_router)
app.include_router(staff_router)
app.include_router(editorial_router)
app.include_router(tech_router)
app.include_router(tech_admin_router)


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
    thumbnailUrl: Optional[str] = None
    license: str
    language: str = "en"
    region: str = "global"
    tags: list[str] = []
    whyItMatters: Optional[str] = None
    takeaways: list[str] = []
    quizPrompt: Optional[str] = None
    quizOptions: list[str] = []
    quizAnswerIndex: Optional[int] = None
    mediaType: str = "image"
    videoUrl: Optional[str] = None
    hostedVideoUrl: Optional[str] = None
    videoMimeType: Optional[str] = None
    videoDurationMs: Optional[int] = None
    posterUrl: Optional[str] = None
    recommendationReason: Optional[str] = None
    recommendationLabel: Optional[str] = None
    publisherLogoUrl: Optional[str] = None


class FeedResponse(BaseModel):
    articles: list[ArticleDto]
    nextCursor: Optional[str] = None
    generatedAtEpochMillis: int


class UserStateSyncRequest(BaseModel):
    deviceId: str = ""
    savedArticleIds: list[str] = []
    readArticleIds: list[str] = []
    hiddenCategories: list[str] = []
    blockedPublisherIds: list[str] = []
    blockedKeywords: list[str] = []
    favoriteTopics: list[str] = []
    language: str = "en"
    region: str = "global"
    city: Optional[str] = None
    themeMode: str = "System"
    textSize: str = "Default"


class UserStateSyncResponse(BaseModel):
    accepted: bool
    serverTimeEpochMillis: int


class EventRequest(BaseModel):
    articleId: str = ""
    deviceId: str = "anonymous"
    metadata: dict = {}


class EventResponse(BaseModel):
    accepted: bool
    serverTimeEpochMillis: int


class PostcardEventRequest(BaseModel):
    postcardId: str
    action: str
    deviceId: str = "anonymous"


class DeviceRegisterRequest(BaseModel):
    deviceId: str
    fcmToken: str
    platform: str = "android"


class PushOpenRequest(BaseModel):
    deviceId: str = "anonymous"
    articleId: str = ""
    notificationId: Optional[int] = None
    metadata: dict = {}


ADMIN_STATIC_DIR = Path(__file__).parent / "static" / "admin"


def _row_to_dto(
    row: ArticleRow,
    *,
    recommendation_reason: str | None = None,
    recommendation_label: str | None = None,
) -> ArticleDto:
    from feed_quality import has_real_hero_image
    from media_config import article_image_public_url, public_api_configured
    from publisher_logo import domain_from_home_url, publisher_logo_public_path

    raw_image = row.image_url
    raw_thumb = getattr(row, "thumbnail_url", None) or raw_image
    raw_poster = getattr(row, "poster_url", None) or raw_image
    hosted = getattr(row, "hosted_image_url", None)
    has_hero = has_real_hero_image(row)
    # Prefer durable hosted mirror when present (survives CDN IP blocks).
    # Keep publisher URLs as phone hotlink fallbacks alongside the proxy.
    if has_hero and hosted:
        image_url = hosted
        thumbnail_url = hosted
        poster_url = hosted
    elif has_hero and public_api_configured():
        proxy = article_image_public_url(row.id, width=720)
        image_url = proxy
        thumbnail_url = raw_thumb or raw_image
        poster_url = raw_poster or raw_image
    elif has_hero:
        image_url = raw_image
        thumbnail_url = raw_thumb
        poster_url = raw_poster
    else:
        image_url = None
        thumbnail_url = None
        poster_url = None

    logo_domain = domain_from_home_url(getattr(row, "publisher_home_url", None) or "")
    logo_path = publisher_logo_public_path(logo_domain) if logo_domain else ""
    # Prefer absolute API URL when configured so mobile clients can load logos too.
    if logo_path and public_api_configured():
        from media_config import PUBLIC_API_BASE_URL

        logo_url = f"{PUBLIC_API_BASE_URL.rstrip('/')}{logo_path}"
    elif logo_path:
        logo_url = logo_path
    else:
        logo_url = None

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
        imageUrl=image_url,
        thumbnailUrl=thumbnail_url,
        license=row.license,
        language=getattr(row, "language", None) or "en",
        region=getattr(row, "region", None) or "global",
        tags=tags_from_json(getattr(row, "tags", None)),
        whyItMatters=getattr(row, "why_it_matters", None),
        takeaways=takeaways_from_json(getattr(row, "takeaways", None)),
        quizPrompt=getattr(row, "quiz_prompt", None),
        quizOptions=quiz_options_from_json(getattr(row, "quiz_options", None)),
        quizAnswerIndex=getattr(row, "quiz_answer_index", None),
        mediaType=getattr(row, "media_type", None) or "image",
        videoUrl=getattr(row, "video_url", None),
        hostedVideoUrl=getattr(row, "hosted_video_url", None),
        videoMimeType=getattr(row, "video_mime_type", None),
        videoDurationMs=getattr(row, "video_duration_ms", None),
        posterUrl=poster_url,
        recommendationReason=recommendation_reason,
        recommendationLabel=recommendation_label,
        publisherLogoUrl=logo_url,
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


def _has_real_story_image(row: ArticleRow) -> bool:
    """True when the article has a non-generic hero photo in the DB."""
    from image_resolver import is_generic_publisher_image_url

    for attr in ("image_url", "poster_url", "thumbnail_url"):
        url = (getattr(row, attr, None) or "").strip()
        if url and not is_generic_publisher_image_url(url):
            return True
    return False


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
        if REQUIRE_API_KEY:
            raise HTTPException(
                status_code=503,
                detail="API_KEY is not configured (REQUIRE_API_KEY=true)",
            )
        return
    provided = request.headers.get("X-API-Key", "").strip()
    if not api_keys_match(provided, API_KEY):
        raise HTTPException(status_code=401, detail="Invalid or missing API key")


def require_api_key(request: Request) -> None:
    _verify_api_key(request)


def _english_language_values() -> tuple[str, ...]:
    # Historical rows may store "english" from news APIs; treat as English.
    return ("en", "english", "eng")


def _apply_language_scope(query, language: str):
    """Scope articles by UI language.

    - English: English-only (drops mis-tagged non-English).
    - Hindi (hi): prefer Hindi first by filtering to hi|en; ranking boosts Hindi
      on the client. Soft allow English so the feed never empties.
    - Other languages: requested language + English fallback.
    """
    if not language:
        return query
    if language == "en":
        return query.filter(ArticleRow.language.in_(_english_language_values()))
    if language == "hi":
        return query.filter(
            ArticleRow.language.in_(["hi", *_english_language_values()])
        )
    return query.filter(
        ArticleRow.language.in_([language, *_english_language_values()])
    )


def _rows_match_language(rows: list, language: str) -> list:
    if not language:
        return rows
    english = set(_english_language_values())
    if language == "en":
        return [row for row in rows if (row.language or "en") in english]
    if language == "hi":
        # Prefer Hindi rows first, then English fallback.
        hindi = [row for row in rows if (row.language or "en") == "hi"]
        english_rows = [row for row in rows if (row.language or "en") in english]
        return hindi + english_rows
    allowed = {language, *english}
    return [row for row in rows if (row.language or "en") in allowed]


if ADMIN_STATIC_DIR.is_dir():
    app.mount(
        "/admin/assets",
        StaticFiles(directory=ADMIN_STATIC_DIR / "assets"),
        name="admin-assets",
    )

    @app.get("/admin")
    @app.get("/admin/{path:path}")
    def admin_spa(path: str = ""):
        index = ADMIN_STATIC_DIR / "index.html"
        if index.is_file():
            return FileResponse(index)
        raise HTTPException(status_code=404, detail="Admin UI not built")


@app.on_event("startup")
def startup() -> None:
    try:
        with SessionLocal() as session:
            ensure_referral_schema(session.get_bind())
    except Exception as exc:
        logger.warning("Referral schema ensure failed: %s", exc)
    if REQUIRE_API_KEY and not API_KEY:
        # Prefer staying up over hard-crashing the container behind nginx.
        # Ops should still set API_KEY; this only avoids a prolonged 502 outage.
        logger.error(
            "REQUIRE_API_KEY=true but API_KEY is empty — starting anyway; "
            "/v1/* will return 503 until API_KEY is configured."
        )
    if not API_KEY:
        logger.warning(
            "API_KEY is empty — /v1/* routes are unauthenticated. "
            "Set API_KEY (and app NEWS_API_KEY) or REQUIRE_API_KEY=true for production."
        )
    logger.info(
        "Security boot: docs=%s cors_credentials=%s require_api_key=%s",
        _ENABLE_API_DOCS,
        _CORS_ALLOW_CREDENTIALS,
        REQUIRE_API_KEY,
    )

    sentry_dsn = os.getenv("SENTRY_DSN", "").strip()
    if sentry_dsn:
        try:
            import sentry_sdk
            from sentry_sdk.integrations.fastapi import FastApiIntegration

            sentry_sdk.init(dsn=sentry_dsn, integrations=[FastApiIntegration()])
            logger.info("Sentry initialized")
        except Exception as exc:
            logger.warning("Sentry init failed: %s", exc)

    logger.info(
        "Starting EyeNewz API (USE_CELERY_INGEST=%s)",
        USE_CELERY_INGEST,
    )
    with SessionLocal() as session:
        sync_sources_from_config(session)
        try:
            from tech_service import seed_ai_models

            seed_ai_models(session)
        except Exception as exc:
            logger.warning("Tech ModelWatch seed failed: %s", exc)

    if USE_CELERY_INGEST:
        logger.info("Ingest delegated to Celery (USE_CELERY_INGEST=true)")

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
    else:
        scheduler = BackgroundScheduler()
        scheduler.add_job(
            lambda: _scheduled_ingest(),
            "interval",
            minutes=int(os.getenv("INGEST_INTERVAL_MINUTES", "3")),
            id="rss_ingest",
            replace_existing=True,
        )
        scheduler.add_job(
            lambda: _scheduled_auto_approve(),
            "interval",
            minutes=int(os.getenv("AUTO_APPROVE_INTERVAL_MINUTES", "30")),
            id="auto_approve_pending",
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


def _scheduled_auto_approve() -> None:
    try:
        from publish_service import auto_approve_stale_pending

        with SessionLocal() as session:
            approved = auto_approve_stale_pending(session)
        if approved:
            invalidate_feed_cache()
            logger.info("Auto-approved %s stale pending articles", approved)
    except Exception:
        logger.exception("Scheduled auto-approve failed")


@app.get("/health")
def health():
    """Public liveness probe only. Rich ops detail lives under admin /health."""
    now_epoch_ms = int(time.time() * 1000)
    db_ok = False
    try:
        with SessionLocal() as session:
            session.execute(text("SELECT 1"))
            db_ok = True
    except Exception:
        logger.exception("Health check database probe failed")

    status = "ok" if db_ok else "degraded"
    return JSONResponse(
        status_code=200 if db_ok else 503,
        content={"status": status, "time": now_epoch_ms},
    )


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
    content_type: str = "all",
    ranking_variant: str = "",
) -> FeedResponse:
    personalized = bool(device_id and device_id != "anonymous")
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
        contentType=content_type,
        rankingVariant=ranking_variant or "default",
    )
    if not personalized:
        cached = get_cached(cache_id)
        if cached is not None:
            return FeedResponse(**cached)

    hidden = {value for value in hidden_categories.split(",") if value}
    blocked_publishers = {value for value in blocked_publisher_ids.split(",") if value}
    blocked_kw = {value for value in blocked_keywords.split(",") if value}

    with SessionLocal() as session:
        from feed_quality import (
            FEED_REQUIRE_HERO_IMAGE,
            apply_feed_quality_filters,
            feed_cutoff_ms,
        )

        cutoff_ms = feed_cutoff_ms()
        query = (
            session.query(ArticleRow)
            .filter(ArticleRow.published_at_epoch_millis >= cutoff_ms)
            .filter(ArticleRow.publish_status == "published")
        )
        if FEED_REQUIRE_HERO_IMAGE:
            # SQL prefilter: must have image_url or durable hosted mirror.
            query = query.filter(
                or_(
                    (ArticleRow.image_url.isnot(None) & (ArticleRow.image_url != "")),
                    (
                        ArticleRow.hosted_image_url.isnot(None)
                        & (ArticleRow.hosted_image_url != "")
                    ),
                )
            )
        query = _apply_language_scope(query, language)
        # "global" means worldwide / no region filter — otherwise India (and other)
        # published articles are hidden when the app default region is Global.
        if local:
            target_region = (region or "in").strip().lower()
            if target_region and target_region != "global":
                query = query.filter(ArticleRow.region.in_([target_region, "global"]))
        elif region:
            target_region = region.strip().lower()
            if target_region and target_region != "global":
                query = query.filter(ArticleRow.region.in_([target_region, "global"]))
        if category:
            cats = [c.strip() for c in category.split(",") if c.strip()]
            if len(cats) == 1:
                query = query.filter(ArticleRow.category == cats[0])
            elif len(cats) > 1:
                query = query.filter(ArticleRow.category.in_(cats))
        # Prefer freshest first in the DB window; ranking re-scores in memory.
        rows = (
            query.order_by(
                desc(ArticleRow.published_at_epoch_millis),
                desc(ArticleRow.rank_score),
            )
            .limit(FEED_DB_TOP_K)
            .all()
        )
        rows = _apply_filters(rows, hidden, blocked_publishers, blocked_kw)
        rows = apply_feed_quality_filters(rows)
        if content_type == "video":
            rows = [row for row in rows if video_eligible_for_feed(row)]
        else:
            # Permanent product rule: non-video feed cards must have a real story photo.
            rows = [
                row
                for row in rows
                if (row.media_type or "image") != "video" and _has_real_story_image(row)
            ]
        interests = user_interest_by_device(session, device_id)
        topic_affinity = topic_affinity_by_device(session, device_id)
        trending = trending_by_cluster(session)
        trust_scores = source_trust_scores(session)
        profile = get_user_profile(session, device_id) if personalized else None
        user_city = ""
        if profile is not None:
            user_city = (getattr(profile, "city", None) or "").strip()
        favorites = favorite_topics_for_device(session, device_id) if personalized else []
        use_for_you = (ranking_variant or "").strip().lower() in {
            "for_you",
            "foryou",
            "for-you",
        } or not (category or "").strip()
        reason_by_id: dict[str, tuple[str, str]] = {}
        if use_for_you:
            mixed_items = build_for_you_feed(
                rows,
                user_interest_by_category=interests,
                trending_by_cluster=trending,
                source_trust_by_id=trust_scores,
                user_region=region or ("in" if local else "in"),
                topic_affinity=topic_affinity,
                user_city=user_city,
                favorite_labels=favorites,
            )
            rows = [item[0] for item in mixed_items]
            reason_by_id = {item[0].id: (item[1], item[2]) for item in mixed_items}
        else:
            rows = sort_articles_for_feed(
                rows,
                user_interest_by_category=interests,
                trending_by_cluster=trending,
                source_trust_by_id=trust_scores,
                user_region=region or ("in" if local else "in"),
                topic_affinity=topic_affinity,
                ranking_variant=ranking_variant,
                user_city=user_city,
            )
        rows = apply_cluster_dedup(rows)
        mixed_rows = _mix_publisher_diverse(
            rows,
            limit=len(rows),
            max_per_publisher=FEED_MAX_ARTICLES_PER_PUBLISHER,
        )
        mixed_rows = apply_topic_diversity(mixed_rows, limit=len(mixed_rows))
        # Push recently viewed/learned stories to the end so open always feels fresh.
        if personalized:
            seen_ids = recently_seen_article_ids(session, device_id)
            mixed_rows = demote_seen_articles(mixed_rows, seen_ids)
        page, next_cursor = _paginate_rows(mixed_rows, cursor, page_size)

        response = FeedResponse(
            articles=[
                _row_to_dto(
                    row,
                    recommendation_reason=(reason_by_id.get(row.id) or (None, None))[0],
                    recommendation_label=(reason_by_id.get(row.id) or (None, None))[1],
                )
                for row in page
            ],
            nextCursor=next_cursor,
            generatedAtEpochMillis=int(time.time() * 1000),
        )
        if not personalized:
            set_cached(cache_id, response.model_dump())
        return response


@app.get("/v1/feed", response_model=FeedResponse)
def get_feed(
    request: Request,
    cursor: Optional[str] = None,
    pageSize: int = Query(default=FEED_PAGE_SIZE_DEFAULT, ge=1, le=100),
    hiddenCategories: str = Query(default=""),
    blockedPublisherIds: str = Query(default=""),
    blockedKeywords: str = Query(default=""),
    language: str = Query(default=""),
    region: str = Query(default=""),
    category: str = Query(default=""),
    local: bool = Query(default=False),
    deviceId: str = Query(default=""),
    contentType: str = Query(default="all"),
    rankingVariant: str = Query(default=""),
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
        content_type=contentType,
        ranking_variant=rankingVariant,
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
                text("search_vector @@ plainto_tsquery('english', :query)").bindparams(
                    query=needle
                )
            )
            .order_by(
                desc(ArticleRow.rank_score), desc(ArticleRow.published_at_epoch_millis)
            )
        )
        try:
            rows = fts_query.all()
        except Exception:
            rows = []
        if not rows:
            like_needle = f"%{needle}%"
            category_needle = f"%{needle.replace(' ', '')}%"
            rows = (
                session.query(ArticleRow)
                .filter(ArticleRow.publish_status == "published")
                .filter(
                    or_(
                        ArticleRow.headline.ilike(like_needle),
                        ArticleRow.summary.ilike(like_needle),
                        ArticleRow.publisher_name.ilike(like_needle),
                        ArticleRow.category.ilike(category_needle),
                    )
                )
                .order_by(
                    desc(ArticleRow.rank_score),
                    desc(ArticleRow.published_at_epoch_millis),
                )
                .all()
            )
        rows = _rows_match_language(rows, language)
        if region:
            rows = [row for row in rows if row.region in {region, "global"}]
        rows = _apply_filters(rows, hidden, blocked_publishers, set())
        from feed_quality import apply_feed_quality_filters, feed_cutoff_ms

        cutoff = feed_cutoff_ms()
        rows = [row for row in rows if row.published_at_epoch_millis >= cutoff]
        rows = apply_feed_quality_filters(rows)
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


def _maybe_resize_image(
    raw: bytes, content_type: str, width: int, fmt: str = "webp"
) -> tuple[bytes, str]:
    """Downscale large heroes; default WebP, JPEG/PNG when requested (FCM push)."""
    want = (fmt or "webp").strip().lower()
    if want == "jpg":
        want = "jpeg"
    if want not in {"webp", "jpeg", "png"}:
        want = "webp"
    try:
        from io import BytesIO

        from PIL import Image

        image = Image.open(BytesIO(raw))
        image.load()
        if image.width > width:
            ratio = width / float(image.width)
            height = max(1, int(image.height * ratio))
            image = image.resize((width, height), Image.Resampling.LANCZOS)
        if image.mode not in ("RGB", "L"):
            image = image.convert("RGB")
        out = BytesIO()
        if want == "jpeg":
            image.save(out, format="JPEG", quality=85, optimize=True)
            return out.getvalue(), "image/jpeg"
        if want == "png":
            image.save(out, format="PNG", optimize=True)
            return out.getvalue(), "image/png"
        image.save(out, format="WEBP", quality=82, method=4)
        return out.getvalue(), "image/webp"
    except Exception:
        return raw, content_type


def _sniff_image_content_type(
    *,
    url: str,
    body: bytes,
    header_content_type: str,
) -> Optional[str]:
    """Accept real images even when CDNs lie with application/octet-stream."""
    ctype = (header_content_type or "").split(";", 1)[0].strip().lower()
    if ctype.startswith("image/") and "icon" not in ctype:
        return ctype
    if not body:
        return None
    if body[:4] == b"RIFF" and b"WEBP" in body[4:16]:
        return "image/webp"
    if body[:8] == b"\x89PNG\r\n\x1a\n":
        return "image/png"
    if body[:2] == b"\xff\xd8":
        return "image/jpeg"
    if body[:6] in (b"GIF87a", b"GIF89a"):
        return "image/gif"
    path = (url or "").split("?", 1)[0].lower()
    if path.endswith(".webp"):
        return "image/webp"
    if path.endswith(".png"):
        return "image/png"
    if path.endswith((".jpg", ".jpeg")):
        return "image/jpeg"
    if path.endswith(".gif"):
        return "image/gif"
    return None


_IMAGE_PROXY_TIMEOUT = httpx.Timeout(connect=5.0, read=8.0, write=5.0, pool=5.0)
_IMAGE_CACHE_CONTROL = "public, max-age=86400"


def _article_image_response(body: bytes, media_type: str | None = None) -> Response:
    if media_type is None:
        if body[:4] == b"RIFF":
            media_type = "image/webp"
        elif body[:8] == b"\x89PNG\r\n\x1a\n":
            media_type = "image/png"
        elif body[:2] == b"\xff\xd8":
            media_type = "image/jpeg"
        else:
            media_type = "image/webp"
    return Response(
        content=body,
        media_type=media_type,
        headers={"Cache-Control": _IMAGE_CACHE_CONTROL},
    )


@app.get("/v1/publishers/logo")
def publisher_logo(domain: str = Query(..., min_length=3, max_length=253)):
    """Public publisher logo resolver (favicon / apple-touch-icon → 64px WebP)."""
    from publisher_logo import resolve_publisher_logo

    body = resolve_publisher_logo(domain)
    if not body:
        raise HTTPException(status_code=404, detail="Logo not found")
    return Response(
        content=body,
        media_type="image/webp",
        headers={"Cache-Control": "public, max-age=604800"},
    )


@app.get("/v1/articles/{article_id}/image")
def article_image(
    article_id: str,
    w: int = Query(default=720, ge=240, le=1440),
    fmt: str = Query(default="webp", pattern="^(webp|jpeg|jpg|png)$"),
):
    # Public so <img src> works in admin dashboard and clients without custom headers.
    # Hot path: Redis â†’ hosted R2 â†’ stored publisher URLs â†’ budgeted rescue scrape.
    # fmt=jpeg is required for FCM notification.image (WebP often fails in tray).
    from image_resolver import is_generic_publisher_image_url
    from hero_image import HERO_RESCUE_ENABLED, mirror_hero_bytes, resolve_and_apply_hero

    format_name = (fmt or "webp").strip().lower()
    if format_name == "jpg":
        format_name = "jpeg"
    if format_name not in {"webp", "jpeg", "png"}:
        format_name = "webp"

    cached = get_cached_image(article_id, w, format_name)
    if cached:
        media = (
            "image/jpeg"
            if format_name == "jpeg"
            else "image/png"
            if format_name == "png"
            else "image/webp"
        )
        return _article_image_response(cached, media)

    with SessionLocal() as session:
        row = session.get(ArticleRow, article_id)
        if row is None:
            raise HTTPException(status_code=404, detail="Article not found")

        original_url = row.original_url or ""
        image_candidates: list[str] = []

        def add_candidate(url: Optional[str]) -> None:
            if not url or is_generic_publisher_image_url(url):
                return
            if url in image_candidates:
                return
            image_candidates.append(url)

        add_candidate(getattr(row, "hosted_image_url", None))
        add_candidate(row.image_url)
        add_candidate(getattr(row, "poster_url", None))
        add_candidate(getattr(row, "thumbnail_url", None))
        # Universal: try original + upgraded variants for every stored URL so a
        # bad rewrite can never hide a working publisher image.
        from image_resolver import image_url_variants

        for url in list(image_candidates):
            for variant in image_url_variants(url, original_url):
                add_candidate(variant)

    # Browser UA â€” bot UAs are blocked by many news CDNs from this host IP.
    _IMAGE_FETCH_UA = (
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
        "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    )

    def _try_fetch_candidates(candidates: list[str]) -> Optional[Response]:
        if not candidates:
            return None
        with httpx.Client(timeout=_IMAGE_PROXY_TIMEOUT, follow_redirects=True) as client:
            for image_url in candidates:
                if not is_safe_outbound_url(image_url):
                    logger.warning("Blocked unsafe image URL for article %s", article_id)
                    continue
                header_variants = [
                    {
                        "User-Agent": _IMAGE_FETCH_UA,
                        "Accept": "image/webp,image/apng,image/jpeg,image/png,image/*,*/*;q=0.8",
                        "Referer": original_url or image_url,
                    },
                    {
                        "User-Agent": _IMAGE_FETCH_UA,
                        "Accept": "image/avif,image/webp,image/apng,image/*,*/*;q=0.8",
                        "Referer": original_url or image_url,
                    },
                    {
                        "User-Agent": OG_USER_AGENT,
                        "Accept": "image/*,*/*;q=0.8",
                        "Referer": original_url or image_url,
                    },
                ]
                for headers in header_variants:
                    try:
                        image_response = client.get(image_url, headers=headers)
                        image_response.raise_for_status()
                        header_ctype = image_response.headers.get(
                            "content-type", "image/jpeg"
                        )
                        content_type = _sniff_image_content_type(
                            url=image_url,
                            body=image_response.content,
                            header_content_type=header_ctype,
                        )
                        if not content_type:
                            continue
                        if image_url.lower().endswith((".ico", ".svg")):
                            continue
                        body, media_type = _maybe_resize_image(
                            image_response.content, content_type, w, format_name
                        )
                        if len(body) < 8000:
                            continue
                        # Mirror durable copy when we successfully fetched publisher bytes.
                        if "/heroes/" not in image_url:
                            try:
                                with SessionLocal() as session:
                                    row = session.get(ArticleRow, article_id)
                                    if row is not None and not getattr(
                                        row, "hosted_image_url", None
                                    ):
                                        hosted = mirror_hero_bytes(
                                            article_id,
                                            image_response.content,
                                            content_type,
                                        )
                                        if hosted:
                                            row.hosted_image_url = hosted
                                            session.commit()
                            except Exception:
                                pass
                        set_cached_image(article_id, w, body, format_name)
                        # Warm sibling feed widths so next swipe hits Redis.
                        try:
                            from hero_image import warm_hero_image_cache

                            warm_hero_image_cache(
                                article_id,
                                image_response.content,
                                content_type,
                            )
                        except Exception:
                            pass
                        return _article_image_response(body, media_type)
                    except Exception:
                        continue
        return None

    hit = _try_fetch_candidates(image_candidates)
    if hit is not None:
        return hit

    # Rescue: budgeted live re-scrape when all stored URLs fail.
    if HERO_RESCUE_ENABLED:
        try:
            with SessionLocal() as session:
                row = session.get(ArticleRow, article_id)
                if row is not None and row.license != "MetadataOnly":
                    with httpx.Client(
                        timeout=httpx.Timeout(connect=5.0, read=12.0, write=5.0, pool=5.0),
                        follow_redirects=True,
                    ) as client:
                        before = row.image_url
                        resolved = resolve_and_apply_hero(client, row)
                        if resolved:
                            session.commit()
                            rescue_candidates: list[str] = []
                            for url in (
                                getattr(row, "hosted_image_url", None),
                                row.image_url,
                                row.thumbnail_url,
                                row.poster_url,
                            ):
                                if url and url not in rescue_candidates:
                                    rescue_candidates.append(url)
                            # If we already mirrored during resolve, serve that next.
                            hit = _try_fetch_candidates(rescue_candidates)
                            if hit is not None:
                                return hit
                        elif before:
                            session.rollback()
        except Exception:
            pass

    # Never serve solid category placeholders as "hero images" â€” app must hide
    # imageless cards instead of showing purple "World News" blocks.
    raise HTTPException(status_code=404, detail="Image not available")


@app.get("/v1/articles/{article_id}/video")
def article_video(
    article_id: str,
    _: None = Depends(require_api_key),
):
    with SessionLocal() as session:
        row = session.get(ArticleRow, article_id)
        if row is None:
            raise HTTPException(status_code=404, detail="Article not found")

        hosted_url = getattr(row, "hosted_video_url", None)
        if hosted_url and hosted_url.startswith(("http://", "https://")):
            return RedirectResponse(url=hosted_url, status_code=302)

        clip_path = local_video_path(article_id)
        if clip_path.exists() and clip_path.stat().st_size > 0:
            return FileResponse(
                clip_path,
                media_type="video/mp4",
                headers={"Cache-Control": "public, max-age=86400"},
            )

        source_url = getattr(row, "source_video_url", None) or row.video_url
        if source_url and source_url.startswith(("http://", "https://")):
            return RedirectResponse(url=source_url, status_code=302)

        raise HTTPException(status_code=404, detail="Video not available")


@app.post("/v1/sync", response_model=UserStateSyncResponse)
def sync_user_state(request: UserStateSyncRequest, _: None = Depends(require_api_key)):
    device_id = request.deviceId.strip()
    if device_id:
        with SessionLocal() as session:
            upsert_user_profile(
                session,
                device_id=device_id,
                favorite_topics=request.favoriteTopics,
                hidden_categories=request.hiddenCategories,
                blocked_publisher_ids=request.blockedPublisherIds,
                blocked_keywords=request.blockedKeywords,
                language=request.language,
                region=request.region,
                city=request.city,
            )
    return UserStateSyncResponse(
        accepted=True,
        serverTimeEpochMillis=int(time.time() * 1000),
    )


def _record_event(event_type: str, payload: EventRequest) -> EventResponse:
    import json

    article_id = (payload.articleId or "").strip() or "unknown"
    with SessionLocal() as session:
        session.add(
            UserEventRow(
                device_id=payload.deviceId,
                article_id=article_id,
                event_type=event_type,
                metadata_json=json.dumps(payload.metadata),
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


class ReferralAttributeRequest(BaseModel):
    deviceId: str
    referrerUserId: str
    articleId: str = ""


class ReferralCompleteRequest(BaseModel):
    deviceId: str
    articleId: str = ""


@app.post("/api/v1/referrals/attribute")
def referrals_attribute(payload: ReferralAttributeRequest, _: None = Depends(require_api_key)):
    with SessionLocal() as session:
        return attribute_referral(
            session,
            device_id=payload.deviceId,
            referrer_user_id=payload.referrerUserId,
            article_id=payload.articleId,
        )


@app.post("/api/v1/referrals/complete")
def referrals_complete(payload: ReferralCompleteRequest, _: None = Depends(require_api_key)):
    with SessionLocal() as session:
        return complete_referral(
            session,
            device_id=payload.deviceId,
            article_id=payload.articleId,
        )


@app.get("/api/v1/referrals/rewards")
def referrals_rewards(
    userId: str = Query(""),
    _: None = Depends(require_api_key),
):
    with SessionLocal() as session:
        return rewards_for_referrer(session, referrer_user_id=userId)


@app.post("/api/v1/events/bookmark", response_model=EventResponse)
def record_bookmark(payload: EventRequest, _: None = Depends(require_api_key)):
    return _record_event("bookmark", payload)


@app.post("/api/v1/events/like", response_model=EventResponse)
def record_like(payload: EventRequest, _: None = Depends(require_api_key)):
    return _record_event("like", payload)


@app.post("/api/v1/events/hide", response_model=EventResponse)
def record_hide(payload: EventRequest, _: None = Depends(require_api_key)):
    return _record_event("hide", payload)


@app.post("/api/v1/events/skip", response_model=EventResponse)
def record_skip(payload: EventRequest, _: None = Depends(require_api_key)):
    return _record_event("skip", payload)


@app.post("/api/v1/events/video_view", response_model=EventResponse)
def record_video_view(payload: EventRequest, _: None = Depends(require_api_key)):
    return _record_event("video_view", payload)


@app.post("/api/v1/events/notif_open", response_model=EventResponse)
def record_notif_open(payload: EventRequest, _: None = Depends(require_api_key)):
    return _record_event("notif_open", payload)


@app.post("/api/v1/events/ritual_complete", response_model=EventResponse)
def record_ritual_complete(payload: EventRequest, _: None = Depends(require_api_key)):
    return _record_event("ritual_complete", payload)


@app.post("/api/v1/events/hub_switch", response_model=EventResponse)
def record_hub_switch(payload: EventRequest, _: None = Depends(require_api_key)):
    return _record_event("hub_switch", payload)


@app.post("/api/v1/events/discover_section_tap", response_model=EventResponse)
def record_discover_section_tap(payload: EventRequest, _: None = Depends(require_api_key)):
    return _record_event("discover_section_tap", payload)


@app.post("/api/v1/events/session_start", response_model=EventResponse)
def record_session_start(payload: EventRequest, _: None = Depends(require_api_key)):
    return _record_event("session_start", payload)


@app.post("/api/v1/events/postcard", response_model=EventResponse)
def record_postcard_event_route(
    payload: PostcardEventRequest, _: None = Depends(require_api_key)
):
    from postcard_service import record_postcard_event

    with SessionLocal() as session:
        try:
            record_postcard_event(
                session,
                postcard_id=payload.postcardId.strip(),
                device_id=payload.deviceId,
                action=payload.action,
            )
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
    return EventResponse(accepted=True, serverTimeEpochMillis=now_ms())


@app.post("/api/v1/events/push_open", response_model=EventResponse)
def record_push_open(payload: PushOpenRequest, _: None = Depends(require_api_key)):
    import json

    from notification_service import record_notification_open

    with SessionLocal() as session:
        if payload.notificationId:
            record_notification_open(session, payload.notificationId)
        meta = dict(payload.metadata or {})
        if payload.notificationId:
            meta["notificationId"] = str(payload.notificationId)
        session.add(
            UserEventRow(
                device_id=payload.deviceId or "anonymous",
                article_id=payload.articleId or "push",
                event_type="push_open",
                metadata_json=json.dumps(meta),
                recorded_at_epoch_millis=now_ms(),
            )
        )
        session.commit()
    return EventResponse(accepted=True, serverTimeEpochMillis=now_ms())


@app.post("/api/v1/events/learned", response_model=EventResponse)
def record_learned(payload: EventRequest, _: None = Depends(require_api_key)):
    return _record_event("learned", payload)


@app.post("/api/v1/events/ad_impression", response_model=EventResponse)
def record_ad_impression(payload: EventRequest, _: None = Depends(require_api_key)):
    return _record_event("ad_impression", payload)


@app.post("/api/v1/events/ad_click", response_model=EventResponse)
def record_ad_click(payload: EventRequest, _: None = Depends(require_api_key)):
    return _record_event("ad_click", payload)


@app.get("/api/v1/ads/status")
@app.get("/v1/ads/status")
def ads_status(_: None = Depends(require_api_key)):
    from ads_gate import ads_enabled

    with SessionLocal() as session:
        status = ads_enabled(session)
    return {
        "enabled": status["enabled"],
        "d7Retention": status["d7Retention"],
        "d1Retention": status["d1Retention"],
        "threshold": status["threshold"],
        "meetsThreshold": status["meetsThreshold"],
        "forceEnabled": status["forceEnabled"],
    }


@app.get("/v1/postcards/active")
@app.get("/api/v1/postcards/active")
def active_postcards(_: None = Depends(require_api_key)):
    from postcard_service import list_active_postcards

    with SessionLocal() as session:
        return {"postcards": list_active_postcards(session)}


@app.get("/v1/media/postcards/{filename}")
def serve_postcard_media(filename: str):
    from postcard_service import POSTCARD_UPLOAD_DIR

    safe = Path(filename).name
    if safe != filename or ".." in filename:
        raise HTTPException(status_code=400, detail="Invalid filename")
    path = POSTCARD_UPLOAD_DIR / safe
    if not path.is_file():
        raise HTTPException(status_code=404, detail="Not found")
    suffix = path.suffix.lower()
    media_type = {
        ".jpg": "image/jpeg",
        ".jpeg": "image/jpeg",
        ".png": "image/png",
        ".webp": "image/webp",
    }.get(suffix, "application/octet-stream")
    return FileResponse(path, media_type=media_type)


@app.get("/v1/media/editorial/{filename}")
def serve_editorial_media(filename: str):
    from editorial_service import EDITORIAL_UPLOAD_DIR

    safe = Path(filename).name
    if safe != filename or ".." in filename:
        raise HTTPException(status_code=400, detail="Invalid filename")
    path = EDITORIAL_UPLOAD_DIR / safe
    if not path.is_file():
        raise HTTPException(status_code=404, detail="Not found")
    suffix = path.suffix.lower()
    media_type = {
        ".jpg": "image/jpeg",
        ".jpeg": "image/jpeg",
        ".png": "image/png",
        ".webp": "image/webp",
    }.get(suffix, "application/octet-stream")
    return FileResponse(path, media_type=media_type)


@app.post("/api/v1/feed/impression", response_model=EventResponse)
def record_impression(payload: EventRequest, _: None = Depends(require_api_key)):
    from analytics_service import log_feed_impression

    position = int(payload.metadata.get("position", 0))
    dwell_ms = payload.metadata.get("durationMs") or payload.metadata.get("dwellMs")
    with SessionLocal() as session:
        log_feed_impression(
            session,
            device_id=payload.deviceId,
            article_id=payload.articleId,
            position=position,
            event_type="impression",
            dwell_ms=int(dwell_ms) if dwell_ms else None,
            ranking_variant=str(payload.metadata.get("rankingVariant") or ""),
        )
    return EventResponse(accepted=True, serverTimeEpochMillis=now_ms())


@app.post("/api/v1/devices/register")
def register_device(
    body: DeviceRegisterRequest,
    _: None = Depends(require_api_key),
):
    device_id = body.deviceId.strip()
    token = body.fcmToken.strip()
    if not device_id or not token:
        raise HTTPException(
            status_code=400, detail="deviceId and fcmToken are required"
        )

    with SessionLocal() as session:
        existing = (
            session.query(DeviceTokenRow)
            .filter(DeviceTokenRow.device_id == device_id)
            .first()
        )
        now = now_ms()
        if existing is None:
            session.add(
                DeviceTokenRow(
                    device_id=device_id,
                    fcm_token=token,
                    platform=body.platform,
                    created_at_epoch_millis=now,
                    updated_at_epoch_millis=now,
                )
            )
        else:
            existing.fcm_token = token
            existing.platform = body.platform
            if existing.created_at_epoch_millis is None:
                existing.created_at_epoch_millis = existing.updated_at_epoch_millis or now
            existing.updated_at_epoch_millis = now
        session.commit()
    return {"accepted": True, "deviceId": device_id}
