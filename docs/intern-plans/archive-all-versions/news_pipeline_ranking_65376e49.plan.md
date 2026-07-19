---
name: News Pipeline Ranking
overview: "Trusted News already has ~70% of a production news pipeline (Celery ingest, dedup, clustering, heuristic ranking, Redis cache, cursor-based feed API). This plan closes the remaining gaps to match an Inshorts-style architecture: faster ingestion, stronger dedup/diversity, richer scoring, true infinite feed on Android, server-side personalization, production image handling, and optional in-feed video via Media3."
todos:
  - id: phase1-ingest
    content: "Phase 1: Tune ingest to 3min, respect DB source toggles, pipeline metrics, fix cache invalidation on rank recompute"
    status: completed
  - id: phase2-dedup
    content: "Phase 2: Cluster-aware dedup at publish + feed-level cluster/topic diversity; optional embedding dedup with pgvector"
    status: completed
  - id: phase3-scoring
    content: "Phase 3: Refactor ranking_service to 0.40F+0.30I+0.20Tr+0.10P with importance composite and velocity trending"
    status: completed
  - id: phase4-personalization
    content: "Phase 4: Implement user_profiles table, real /v1/sync, server topic affinity, fix view event tracking on swipe"
    status: completed
  - id: phase5-infinite-feed
    content: "Phase 5: Android cursor pagination (pageSize=20), load-more in VerticalPager, append Room cache, fresher Redis TTL"
    status: completed
  - id: phase6-ai-tags
    content: "Phase 6: Expand AI categorization to all LicensedSummary articles with budget caps; expose tags in API"
    status: completed
  - id: phase7-scale-ltr
    content: "Phase 7 (future): DB top-K pagination, impression logging, A/B ranking experiments, learned ranker"
    status: completed
  - id: phase8-images
    content: "Phase 8: Harden hero images — prefetch on pager scroll, placeholder fallbacks, aspect-ratio crop, pause image load off-screen"
    status: completed
  - id: phase9-video
    content: "Phase 9: Media3 in-feed video — MP4/HLS/DASH, autoplay visible card, pause on scroll, backend videoUrl extraction"
    status: completed
  - id: phase1-sources
    content: "Phase 1 (sources): Multi-provider strategy — 48 RSS + 5 news APIs via ENABLED_NEWS_PROVIDERS, per-provider rate limits and admin toggles"
    status: completed
isProject: false
---

# Production News Ingestion & Ranking Pipeline

## Current state vs target

Your app already implements most of the architecture you described. The work is **evolution, not greenfield**.

| Capability | Today | Target |
|------------|-------|--------|
| Collection (24×7) | Celery Beat every **10 min**; ~48 RSS + 5 optional APIs | Every **1–5 min**; source registry driven by DB |
| Deduplication | URL hash + headline `SequenceMatcher` (0.88) | Same + **embedding similarity** for cross-headline same-story detection |
| AI categorization | Per-source category + optional NVIDIA NIM | **All published articles** get AI category/tags when enabled |
| Freshness / Importance / Trending | Freshness + trust + cluster trending | Explicit **importance** signal; velocity-based trending |
| Final ranking | `0.30F + 0.20T + 0.20Tr + 0.15L + 0.10I + 0.05B` | Align to `0.40F + 0.30I + 0.20Tr + 0.10P` with feed-level diversity |
| Infinite feed | Server cursor pagination exists | **Android follows `nextCursor`** with load-more |
| Continuous updates | 10-min ingest + 90s Redis cache | Event-driven cache invalidation + optional top-story push |
| Personalization | Device events (view/share/bookmark) only | **Persisted user profiles** + `favoriteTopics` on server |
| Hero images | Coil3 + backend `/v1/articles/{id}/image` proxy; OG fetch at ingest | Prefetch, off-screen cancel, category placeholders |
| In-feed video | **Not implemented** (no Media3) | Media3 ExoPlayer: MP4/HLS/DASH, autoplay, pause on scroll |
| News sources | **48 RSS** + **5 API providers** built-in; prod default `rss` only | **Multiple providers** enabled per env; admin toggles per source |

---

## News sources: not 2 APIs — multiple providers

The plan uses **all configured sources**, not a 2-API limit.

| Source type | Count | Providers |
|-------------|-------|-----------|
| **RSS feeds** | ~48 hardcoded in [`ingest.py`](trusted-news/backend/api/ingest.py) `FEED_SOURCES` | Reuters-style publishers: TechCrunch, The Hindu, Mint, NASA, HN, etc. |
| **News APIs** | **5** optional third-party fetchers | NewsData.io, GNews, Currents, Mediastack, NewsAPI.org |

**How they are enabled** (comma-separated `ENABLED_NEWS_PROVIDERS`):

```
# .env.example — all providers when keys are set
ENABLED_NEWS_PROVIDERS=rss,newsdata,gnews,currents,mediastack,newsapi

# docker-compose.yml default — RSS only (no API keys required)
ENABLED_NEWS_PROVIDERS=rss
```

**Recommended production strategy (add to Phase 1):**

1. **Tier 1 (always on):** `rss` — free, no quota, ~48 feeds.
2. **Tier 2 (enable as keys are added):** Start with **NewsData.io + GNews** for India/English coverage; add Currents, Mediastack, NewsAPI.org for redundancy.
3. **Per-provider caps:** Existing `NEWS_PROVIDER_TARGET_ARTICLES` (default 150/cycle) and `NEWS_PROVIDER_REQUEST_LIMIT` (4 requests) prevent quota burn.
4. **Admin control:** Phase 1.2 makes `sources.enabled` in PostgreSQL respected — disable noisy feeds without redeploy.
5. **Deduplication across providers:** Clustering + headline dedup ensures the same story from RSS + NewsAPI appears once.

No architectural change needed to support multiple APIs — the code already fans out to all enabled providers in `_enabled_providers()`. The work is **configuration, rate-limit tuning, and admin visibility** (which providers fetched how many articles this cycle).

```mermaid
flowchart TB
    subgraph sources [Sources]
        RSS[RSS_FEEDS]
        APIs[NewsAPIs]
    end

    subgraph ingest [IngestLayer]
        Collector[ingest_all_feeds]
        Dedup[dedup.py]
        Raw[(raw_articles)]
    end

    subgraph process [ProcessLayer]
        Publish[publish_service]
        Cluster[cluster_service]
        AI[ai_summary_service]
        Quality[quality_service]
    end

    subgraph rank [RankLayer]
        Score[ranking_service]
        Recompute[Celery_recompute_15min]
        FeedSort[sort_articles_for_feed]
    end

    subgraph serve [ServeLayer]
        PG[(PostgreSQL)]
        Redis[(Redis_feed_cache)]
        API["GET /v1/feed"]
    end

    subgraph client [Android]
        Ktor[KtorNewsRemoteDataSource]
        Room[(Room_100_items)]
        Pager[VerticalPager]
    end

    RSS --> Collector
    APIs --> Collector
    Collector --> Dedup --> Raw
    Raw --> Publish
    Publish --> Cluster
    Publish --> AI
    Publish --> Quality
    Quality --> Score --> PG
    Recompute --> PG
    PG --> FeedSort --> API
    FeedSort --> Redis
    API --> Ktor --> Room --> Pager
```

Key existing files:
- Ingest: [`trusted-news/backend/api/ingest.py`](trusted-news/backend/api/ingest.py)
- Dedup: [`trusted-news/backend/api/dedup.py`](trusted-news/backend/api/dedup.py)
- Ranking: [`trusted-news/backend/api/ranking_service.py`](trusted-news/backend/api/ranking_service.py)
- Feed API: [`trusted-news/backend/api/main.py`](trusted-news/backend/api/main.py)
- Client fetch: [`trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/core/network/KtorNewsRemoteDataSource.kt`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/core/network/KtorNewsRemoteDataSource.kt)
- Feed UI: [`trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/)

---

## Phase 1 — Faster ingestion & pipeline hardening (backend)

**Goal:** Match the "every 1–5 minutes" collector cadence and make the pipeline observable.

### 1.1 Tune ingest frequency
- Change `INGEST_INTERVAL_MINUTES` default from `10` → `3` in [`celery_app.py`](trusted-news/backend/api/celery_app.py) and [`.env.example`](trusted-news/backend/.env.example).
- Keep `publish-raw-articles` at 5 min (or reduce to 2 min) so raw backlog clears quickly.
- Add startup ingest on Celery path (currently only APScheduler fallback runs immediate ingest) in [`main.py`](trusted-news/backend/api/main.py).

### 1.2 Respect DB source toggles
- Today ingest iterates hardcoded `FEED_SOURCES` and ignores `sources.enabled` in DB.
- Update [`ingest.py`](trusted-news/backend/api/ingest.py) + [`source_service.py`](trusted-news/backend/api/source_service.py) to load enabled sources from PostgreSQL, with code-defined list as seed/sync only.
- Enables admin to disable noisy feeds without redeploy.

### 1.3 Pipeline metrics
- Extend [`ingest_status.py`](trusted-news/backend/api/ingest_status.py) to store per-cycle counts: `fetched`, `duplicates_removed`, `raw_staged`, `published`, `pending_review`.
- Surface in `/health` and admin dashboard — mirrors your "1000 → 650 unique" funnel.

### 1.4 Fix cache invalidation gap
- [`tasks.recompute_rankings`](trusted-news/backend/api/tasks.py) updates `rank_score` but does not call `invalidate_feed_cache()` — add invalidation after rank recompute and publish.

### 1.5 Multi-provider source strategy
- Document recommended `ENABLED_NEWS_PROVIDERS` tiers in [`.env.example`](trusted-news/backend/.env.example).
- Add per-provider fetch counts to ingest metrics (e.g. `rss: 420`, `newsdata: 80`, `gnews: 65`).
- Log API quota usage via existing [`api_usage.py`](trusted-news/backend/api/api_usage.py); surface in admin dashboard.
- Respect `sources.enabled` so admin can turn off individual RSS feeds or API providers without code changes.

---

## Phase 2 — Deduplication & feed diversity

**Goal:** One canonical story per event; no near-duplicate cards in the feed.

### 2.1 Strengthen dedup (incremental)
**Short term (no new infra):**
- Lower duplicate risk at publish: compare new articles against recent cluster **representative headlines**, not just flat 1000-headline list in [`publish_service.py`](trusted-news/backend/api/publish_service.py).
- Add `canonical_cluster_id` logic: when a new article matches an existing cluster, mark as duplicate and skip publish (keep cluster's best article by trust + freshness).

**Medium term (embedding dedup):**
- Add optional `headline_embedding vector(384)` column on `articles` / `article_clusters` via Alembic migration in [`models.py`](trusted-news/backend/api/models.py).
- New module `embedding_service.py`: batch-embed headlines via existing NVIDIA NIM or a lightweight local model; cosine similarity threshold ~0.92 for same-story detection when headlines differ ("Apple launches iPhone" vs "Apple unveils new iPhone").
- Use pgvector extension in PostgreSQL (already in Docker stack or add to `docker-compose.yml`).

### 2.2 Feed-level diversity
In [`main.py`](trusted-news/backend/api/main.py) `_build_feed_response`, after `sort_articles_for_feed`:
- **Cluster dedup:** max 1 article per `cluster_id` in top N positions (default top 50).
- **Topic diversity:** round-robin across categories after publisher cap (`FEED_MAX_ARTICLES_PER_PUBLISHER` already exists).
- Prevents three iPhone stories back-to-back even if individually ranked high.

---

## Phase 3 — Scoring model alignment

**Goal:** Explicit Freshness, Importance, Trending, Personalization components matching your formula.

### 3.1 Refactor [`ranking_service.py`](trusted-news/backend/api/ranking_service.py)

Introduce named component scores stored on `articles` (new nullable columns or JSON `rank_components`):

```
final = 0.40 × freshness + 0.30 × importance + 0.20 × trending + 0.10 × personalization
```

| Component | Implementation |
|-----------|----------------|
| **Freshness** | Keep step function; expose 0–100 scale in API for debugging |
| **Importance** | New composite: `source.trust_score` (40%) + `quality_service` score (30%) + cluster source count normalized (20%) + editor_boost (10%) |
| **Trending** | Upgrade [`cluster_service.py`](trusted-news/backend/api/cluster_service.py): velocity = `new_sources_last_6h / cluster_age_hours` with exponential decay; replace flat +0.5 counter |
| **Personalization** | Per-request in `sort_articles_for_feed` using device interest map (Phase 4) |

Keep sensitive-category and low-AI-confidence downrank modifiers.

### 3.2 Importance at ingest
- Run [`quality_service.py`](trusted-news/backend/api/quality_service.py) score through to `importance` base at publish time.
- Optionally call AI (`ai_summary_service.py`) to assign `importance_hint` (1–100) for major stories — store in `why_it_matters` / new field.

### 3.3 Deferred: external trend signals
- Google Trends, X/Reddit APIs, search volume — **Phase 6 optional**; requires API keys and rate-limit budget. Internal cluster velocity + user events are sufficient for v1.

---

## Phase 4 — Personalization & user profiles

**Goal:** Two users at the same moment see different top stories.

### 4.1 Persist user preferences (replace stub)
- Implement `POST /v1/sync` in [`main.py`](trusted-news/backend/api/main.py): upsert `user_profiles` table (`device_id`, `favorite_topics`, `hidden_categories`, `blocked_*`, `language`, `region`, `updated_at`).
- New migration + model in [`models.py`](trusted-news/backend/api/models.py).

### 4.2 Server-side topic affinity
- Extend [`analytics_service.py`](trusted-news/backend/api/analytics_service.py):
  - Merge `user_events` category weights with `favorite_topics` keyword affinity (match against `tags` + headline).
  - Add **dwell time** weight when view events include `durationMs` (extend event DTO + `NewsAnalytics.kt`).
- Pass merged profile into `sort_articles_for_feed` as `personalization` component.

### 4.3 Client wiring
- Send `favoriteTopics` already in preferences — ensure [`KtorNewsRemoteDataSource`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/core/network/KtorNewsRemoteDataSource.kt) includes them as query param or via sync on app launch.
- Call `POST /v1/sync` on preference change and app startup from [`NewsUseCases`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/core/domain/NewsUseCases.kt).

### 4.4 Fix view tracking
- Fire `recordView` when user swipes to a new card in [`FeedViewModel`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedViewModel.kt) (debounced 2s dwell) — currently only share/bookmark reach the server.

---

## Phase 5 — Infinite feed & near-real-time updates (Android + API)

**Goal:** `GET /v1/feed?page=1` → 20 stories; scroll loads page 2, 3, … indefinitely.

### 5.1 Cursor pagination in client
Refactor [`KtorNewsRemoteDataSource`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/core/network/KtorNewsRemoteDataSource.kt):
- Change `latestArticles()` → paginated API using existing `MobileNewsApi` contract (already defined, unused).
- Default `pageSize=20` (match Inshorts-style batch).
- `FeedRepository` / `RoomArticleRepository`: **append** on load-more instead of replace-all; track `nextCursor` in memory or Room metadata table.

### 5.2 Load-more in VerticalPager
In [`FeedViewModel`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedViewModel.kt) + [`FeedRoute`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedRoute.kt):
- When user reaches `pageCount - 3`, trigger `loadMoreFeed()`.
- Replace `AllCaughtUpCard` with "Loading more…" / "Pull to refresh for latest" only when `nextCursor == null`.
- Raise Room cache limit from 100 → 500 (`ArticleDao` LIMIT).

### 5.3 Fresher feed at top
- Reduce `FEED_CACHE_TTL_SECONDS` from 90 → 30 for default feed; **skip cache** when `deviceId` present (personalized feeds should not share cache key).
- Update [`feed_cache.py`](trusted-news/backend/api/feed_cache.py) cache key to include `deviceId` hash when personalization is active.
- On new high-rank article publish, optionally push via existing [`breaking_news.py`](trusted-news/backend/api/breaking_news.py) FCM path for stories with `importance >= 90`.

### 5.4 Background sync
- Reduce WorkManager interval from 2h → 30min in [`NewsSyncScheduler`](trusted-news/androidApp/src/main/kotlin/com/prod/contentnews/sync/NewsSyncScheduler.kt) for fresher offline cache.

---

## Phase 6 — AI categorization at scale

**Goal:** Every article auto-tagged Sports / Politics / Technology / etc.

### 6.1 Expand AI enrichment
- In [`publish_service.py`](trusted-news/backend/api/publish_service.py), run `ai_summary_service` for **all** `LicensedSummary` articles (not only `MetadataOnly`), gated by `AI_ENRICHMENT_ENABLED` env flag and daily budget cap.
- AI returns: `category`, `tags[]`, `importance_hint`, `why_it_matters`.
- Fallback: keep source-config category when AI confidence < 0.6.

### 6.2 Expose tags in API (optional)
- Add `tags` and `whyItMatters` to `ArticleDto` in feed response for richer Discover/topic feeds.

---

## Phase 8 — Hero images on feed cards

**Goal:** Every post shows a fast, reliable hero image — critical for Inshorts-style UX.

### What exists today

- **Ingest:** RSS `media:content` / enclosures, API `image_url` fields, OG/Twitter meta scrape ([`ingest.py`](trusted-news/backend/api/ingest.py) `_fetch_og_image`, `_image_url`).
- **Serve:** `imageUrl` on `ArticleDto`; proxy endpoint `GET /v1/articles/{id}/image` upgrades thumbnails and handles hotlink/CORS issues.
- **Client:** Coil 3 `SubcomposeAsyncImage` in [`InshortsArticleCard`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt); loads via [`heroImageModel()`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/util/ArticleImageUrls.kt) → backend proxy.
- **Gap:** `MetadataOnly` sources (HN, OpenAI mirror) intentionally have no image. No prefetch, no off-screen cancellation, no category placeholder art.

### 8.1 Image pipeline hardening (backend)
- Increase OG backfill budget during publish for articles missing `image_url` (quality score already penalizes no image).
- Store `image_aspect_ratio` optional field when OG dimensions are known.
- Add `thumbnailUrl` (smaller) + `imageUrl` (full) in API for faster first paint.
- CDN cache headers on `/v1/articles/{id}/image` (currently proxied per request).

### 8.2 Feed image UX (Android)
- **Prefetch:** When pager lands on page N, prefetch images for N+1 and N+2 via Coil `ImageLoader.enqueue`.
- **Off-screen cancel:** Use `VerticalPager` `beyondViewportPageCount = 1` + dispose image requests when page leaves viewport.
- **Placeholder:** Category-based gradient/illustration when `imageUrl` is null (instead of empty grey box).
- **Progressive load:** Show blurred thumbnail (if `thumbnailUrl` exists) then crossfade to full image.
- **Pause on scroll:** Stop/defer image decode for non-visible pages (pairs with video pause logic in Phase 9).

### 8.3 Image + infinite scroll integration
- Tie prefetch to Phase 5 load-more: prefetch next page's hero images when `loadMoreFeed()` is triggered.
- Disk cache policy in [`ContentNewsApplication`](trusted-news/androidApp/src/main/kotlin/com/prod/contentnews/ContentNewsApplication.kt): raise disk cache size for offline feed browsing.

---

## Phase 9 — In-feed video with Media3

**Goal:** Short video clips in the feed (where sources provide them) with TikTok/Inshorts-style autoplay and pause-on-scroll.

### Current state: not implemented

- No `androidx.media3` dependency in Gradle.
- `Article` model has `imageUrl` only — no `videoUrl`, `mediaType`, or `durationMs`.
- Feed opens publisher URL in browser; no inline playback.

### 9.1 Data model & ingest

Add to `articles` table and `ArticleDto`:

```
media_type: "image" | "video" | "none"   -- default "image"
video_url: TEXT nullable
video_mime_type: TEXT nullable           -- video/mp4, application/x-mpegURL, application/dash+xml
video_duration_ms: INT nullable
poster_url: TEXT nullable                  -- fallback still frame
```

**Ingest extraction** in [`ingest.py`](trusted-news/backend/api/ingest.py):
- RSS: `media:content` / `enclosure` with `type` starting `video/`; YouTube/Vimeo embed URLs in content HTML.
- API providers: map provider video fields where available (NewsData `video_url`, etc.).
- OG meta: `og:video`, `og:video:url`, `twitter:player:stream`.
- **Copyright guard:** Only store video URLs from licensed feeds or provider-supplied CDN URLs — do not scrape/host publisher video files. Link-out fallback when rights are unclear.

### 9.2 Android Media3 integration

Add to `androidApp/build.gradle.kts`:

```kotlin
implementation("androidx.media3:media3-exoplayer:1.x")
implementation("androidx.media3:media3-exoplayer-hls:1.x")
implementation("androidx.media3:media3-exoplayer-dash:1.x")
implementation("androidx.media3:media3-ui:1.x")
```

New `FeedVideoPlayer.kt` (androidMain — Media3 is Android-only):

| Concern | Media3 approach |
|---------|-----------------|
| **MP4** | `ProgressiveMediaSource` / default `MediaItem.fromUri()` |
| **HLS (.m3u8)** | `HlsMediaSource` via `media3-exoplayer-hls` |
| **DASH** | `DashMediaSource` via `media3-exoplayer-dash` |
| **Buffering** | ExoPlayer default `LoadControl`; show `PlayerView` buffering indicator |
| **Autoplay** | `player.playWhenReady = true` when card is **settled** in pager |
| **Pause on scroll** | `LaunchedEffect(pagerState.currentPage)` — pause/release player when `page != currentPage`; single shared `ExoPlayer` instance swapped per card (memory-safe) |
| **Mute by default** | `player.volume = 0f` until user taps unmute (standard news-app UX) |
| **Lifecycle** | `DisposableEffect` release player on dispose; pause in `onStop` |

### 9.3 Feed card layout

Update `InshortsArticleCard`:
- If `mediaType == "video"` and `videoUrl` present → render `FeedVideoPlayer` in hero section.
- Else → existing `SubcomposeAsyncImage` path (Phase 8).
- Poster image shown until `STATE_READY`.

### 9.4 Pager integration (critical for pause-on-scroll)

```kotlin
// FeedScreen.kt — observe settled page, not just currentPage
LaunchedEffect(pagerState.settledPage) {
    viewModel.onVisibleArticleChanged(articles.getOrNull(pagerState.settledPage))
}
```

`FeedViewModel` holds `activeVideoArticleId`; only that card's player plays. All others paused.

### 9.5 Ranking & feed mix

- Optional `content_type` filter on `GET /v1/feed` (`image`, `video`, `all`).
- Ranking: slight freshness boost for video posts when user has high video engagement (extend Phase 4 events with `video_view` + `watch_duration_ms`).
- **V1 scope:** Ship video for articles that already have `video_url` from ingest; no separate video-only source required initially.

### 9.6 Risks

- **Bandwidth/battery:** Autoplay muted video still costs data — respect "Wi-Fi only video" setting in `UserNewsPreferences`.
- **Publisher TOS:** Many RSS feeds are image+text only; video will be a minority of cards initially.
- **KMP:** Video player stays in `androidMain`; iOS would use AVPlayer in a later phase.

```mermaid
flowchart LR
    subgraph ingest [Ingest]
        RSS[RSS_media_enclosure]
        API[API_video_url]
        OG[OG_video_meta]
    end

    subgraph backend [Backend]
        Article[articles.video_url]
        FeedAPI["GET /v1/feed"]
    end

    subgraph android [Android]
        Pager[VerticalPager]
        Media3[ExoPlayer_Media3]
        Coil[Coil3_images]
    end

    RSS --> Article
    API --> Article
    OG --> Article
    Article --> FeedAPI
    FeedAPI --> Pager
    Pager -->|"mediaType=video"| Media3
    Pager -->|"mediaType=image"| Coil
```

---

## Phase 7 — Scale & learning-to-rank (future)

Not required for initial launch but aligns with "world's best news app":

- **DB top-K:** Replace in-memory sort of 30-day articles in `_build_feed_response` with SQL `ORDER BY rank_score DESC LIMIT 500` + keyset pagination on `(rank_score, id)`.
- **Feature logging:** Log `(article_id, position, impression, click, dwell_ms)` to `feed_impressions` table for offline training.
- **A/B framework:** `ranking_variant` query param or device hash → experiment buckets.
- **Learned ranker:** Train LambdaMART or lightweight neural ranker on logged features; shadow-mode compare against heuristic.

---

## Data model changes (summary)

New/modified PostgreSQL objects:

```sql
-- user_profiles (new)
device_id TEXT PRIMARY KEY,
favorite_topics JSONB,
hidden_categories JSONB,
blocked_publisher_ids JSONB,
blocked_keywords JSONB,
language TEXT, region TEXT,
updated_at TIMESTAMPTZ

-- articles (add)
importance_score FLOAT,
rank_components JSONB,  -- {freshness, importance, trending, personalization}
headline_embedding vector(384),  -- optional, Phase 2
media_type TEXT DEFAULT 'image',
video_url TEXT,
video_mime_type TEXT,
video_duration_ms INT,
poster_url TEXT,
thumbnail_url TEXT

-- feed_impressions (Phase 7)
device_id, article_id, position, event_type, created_at
```

---

## Configuration additions

| Env var | Purpose | Suggested default |
|---------|---------|-------------------|
| `INGEST_INTERVAL_MINUTES` | Collector cadence | `3` |
| `FEED_PAGE_SIZE_DEFAULT` | API default page size | `20` |
| `FEED_CACHE_TTL_SECONDS` | Redis TTL | `30` |
| `CLUSTER_DEDUP_TOP_N` | Feed cluster dedup window | `50` |
| `AI_ENRICHMENT_ENABLED` | Batch AI tagging | `true` |
| `EMBEDDING_DEDUP_ENABLED` | Vector dedup | `false` (enable Phase 2) |
| `RANKING_WEIGHTS` | JSON override for formula | optional |
| `ENABLED_NEWS_PROVIDERS` | Comma-separated source types | `rss,newsdata,gnews` (prod starter) |
| `VIDEO_AUTOPLAY_ENABLED` | In-feed video autoplay | `true` |
| `VIDEO_WIFI_ONLY` | Block cellular video autoplay | `false` |

---

## Testing strategy

- **Backend unit tests:** `ranking_service` component math, cluster velocity, feed diversity ordering, dedup edge cases — extend [`backend/api/test_ranking_service.py`](trusted-news/backend/api/) if present or add.
- **Integration test:** ingest fixture RSS → raw → publish → feed returns deduplicated ranked list.
- **Android:** `FeedViewModel` load-more triggers at pager threshold; Room append preserves order.
- **Manual:** Admin dashboard ingest funnel counts; two device IDs with different event histories get different top-5 stories.

---

## Recommended implementation order

```mermaid
gantt
    title Implementation_phases
    dateFormat YYYY-MM-DD
    section Foundation
    Phase1_ingest_hardening     :p1, 2026-07-07, 3d
    Phase2_dedup_diversity      :p2, after p1, 4d
    section Ranking
    Phase3_scoring_model        :p3, after p1, 3d
    Phase4_personalization      :p4, after p3, 4d
    section Client
    Phase5_infinite_feed        :p5, after p3, 5d
    section AI
    Phase6_ai_categorization    :p6, after p2, 3d
    section Media
    Phase8_hero_images          :p8, after p5, 3d
    Phase9_media3_video         :p9, after p8, 5d
```

**Critical path:** Phase 1 → Phase 3 → Phase 5 → Phase 8 (feed UX: infinite scroll + polished images).
Phase 9 (video) can follow Phase 8; Phase 4 and 6 can parallelize after Phase 3.

---

## Risk & constraints

- **Copyright model unchanged:** link-out summaries only; no full-article scraping.
- **API costs:** More frequent ingest + AI enrichment increases NVIDIA/API provider spend — add daily budgets in `ai_summary_service.py` and `api_usage.py`.
- **Personalized cache:** Must not serve User A's ranked feed to User B — partition Redis keys by `deviceId`.
- **Embedding dedup:** Adds pgvector dependency; keep behind feature flag until validated.
- **Video rights:** Store and play only provider-licensed or embed URLs; default to image card + link-out when uncertain.
- **API quota:** Enabling all 5 news APIs increases cost — use tiered rollout (RSS + 2 APIs first, expand based on dedup yield).
