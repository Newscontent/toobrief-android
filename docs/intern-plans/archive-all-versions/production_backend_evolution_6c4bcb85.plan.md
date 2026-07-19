---
name: Production Backend Evolution
overview: Your architecture plan is sound and achievable, but it should be treated as a phased evolution of the existing FastAPI monolith—not a greenfield rewrite. Roughly 40% of “Week 1–2” is already live; the highest-value next steps are queue-backed ingest, better dedup/clustering, and analytics—while deferring admin dashboard, Meilisearch, and full AI until legal/ops are ready.
todos:
  - id: phase1-sources
    content: "Phase 1: Add sources + api_usage tables; improve dedup in ingest.py; keep /v1/feed contract"
    status: completed
  - id: phase2-celery
    content: "Phase 2: Add Redis + Celery + Beat to docker-compose; move ingest off APScheduler into workers"
    status: completed
  - id: phase2-raw-articles
    content: "Phase 2: Introduce raw_articles pipeline and optional Redis feed cache"
    status: completed
  - id: phase3-cluster-ai
    content: "Phase 3: Clustering + scoped AI enrichment + quality/auto-publish rules (legal review first)"
    status: completed
  - id: phase4-analytics-ranking
    content: "Phase 4: user_events API, server-side ranking, FCM, admin API, search upgrade"
    status: completed
isProject: false
---

# Production Backend Architecture — Assessment and Phased Plan

## Verdict: Yes, we can do it — but evolve, don’t rewrite

The plan is **directionally correct** for a real news product. The stack (FastAPI, PostgreSQL, Redis, Celery, Nginx, Docker) is a standard, production-grade choice.

**However:** your repo already implements a working **MVP ingest + feed pipeline**. A full folder restructure (`backend/app/services/workers/...`) plus 14 micro-services in 4 weeks would duplicate what exists and risk breaking the live Android app.

**Recommended strategy:** keep the current deploy path ([`backend/api/`](backend/api/)), add services incrementally behind the same API contract the app already uses (`GET /v1/feed`, `GET /v1/articles/{id}/image`).

```mermaid
flowchart LR
  subgraph today [Today]
    Scheduler[APScheduler_in_API]
    Ingest[ingest.py_monolith]
    PG[(PostgreSQL_articles)]
    API[FastAPI_main.py]
    App[Android_Room_cache]
    Scheduler --> Ingest --> PG --> API --> App
  end

  subgraph phase2 [Phase_2_target]
    Beat[Celery_Beat]
    Queue[Redis_queue]
    Workers[Fetch_Dedup_AI_workers]
    RawDB[(raw_articles_clusters)]
    PubDB[(published_articles)]
    Cache[Redis_feed_cache]
    Beat --> Queue --> Workers --> RawDB --> PubDB --> Cache --> API
  end
```

---

## What you already have (don’t rebuild)

| Your plan item | Current state |
|----------------|---------------|
| FastAPI backend | Live — [`backend/api/main.py`](backend/api/main.py) |
| PostgreSQL | Live — single `articles` table — [`backend/api/models.py`](backend/api/models.py) |
| RSS + NewsData/GNews/Currents/Mediastack/NewsAPI | Live — [`backend/api/ingest.py`](backend/api/ingest.py), env in `backend/.env` |
| Scheduler every ~10 min | Live — APScheduler + background startup ingest |
| Dedup (basic) | Headline normalization per ingest cycle |
| Feed API | `GET /v1/feed` with publisher diversity — [`backend/api/main.py`](backend/api/main.py) |
| 60-word summaries | Rule-based trim + OG/meta — [`backend/api/summarize.py`](backend/api/summarize.py) (**not LLM**) |
| VPS + Docker + Nginx | Live at `api.cubicalrants.cloud` |
| Android integration | Only calls `/v1/feed` + image proxy — [`KtorNewsRemoteDataSource.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/core/network/KtorNewsRemoteDataSource.kt) |

**Week 1–2 of your roadmap is largely done** as a monolith. Weeks 3–4 (admin, search, push, analytics, monitoring) are mostly **not started**.

---

## Gaps vs your full vision

| Capability | Gap | Priority |
|------------|-----|----------|
| Celery + Redis queue | Ingest runs inside API process | **High** — next infra step |
| `sources` / `api_usage` tables | Keys only in `.env` | **High** |
| `raw_articles` + pipeline stages | Direct upsert to `articles` | **Medium** |
| Story clustering | URL/headline dedup only | **Medium** |
| AI summary (Gemini/OpenAI) | Explicitly avoided today for licensing | **Medium** — needs legal review |
| Auto-publish vs admin review | Everything auto-publishes | **Low** until sensitive categories matter |
| Ranking engine + user interest | Client-side sort; server mixes publishers only | **Medium** |
| Redis feed cache | DB query every request | **Medium** at scale |
| Analytics (`POST /events/*`) | No app events sent | **Medium** |
| FCM breaking news | Not in Android manifest | **Low** for MVP |
| Meilisearch | `ILIKE` search in Postgres | **Low** — PG is enough for now |
| Next.js admin dashboard | None | **Low** — API-first admin later |
| Grafana/Prometheus/Sentry | Logs + `/health` only | **Low** — start with Sentry + file logs |

---

## VPS reality check

Current server: **~2 vCPU, 8 GB RAM, 96 GB disk** (close to your 4 vCPU / 8 GB minimum).

Running **all at once** (API + Postgres + Redis + multiple Celery workers + Celery Beat + Meilisearch + Next.js admin + Grafana) on 2 vCPU will be tight.

**Practical hosting split:**

- **Phase 2 (now):** Postgres + Redis + API + 1–2 Celery workers + Beat on same VPS
- **Phase 3+:** Add Meilisearch or admin only if RAM/CPU allows; otherwise upgrade VPS or move search/admin to a second small instance

---

## Recommended build order (realistic)

### Phase 1 — Stabilize MVP (1–2 weeks, minimal risk)

Goal: reliable feed for Android without architectural churn.

- Keep monolithic ingest; tune `INGEST_INTERVAL_MINUTES`, provider quotas, `FEED_MAX_ARTICLES_PER_PUBLISHER`
- Add **`sources` table** + move API keys out of flat `.env` into DB (keys still server-only)
- Improve dedup: URL canonicalization + fuzzy headline similarity (extend [`ingest.py`](backend/api/ingest.py), no new services yet)
- Add lightweight **`api_usage`** logging per provider (quota/cost tracking)
- **Do not** rename routes to `/api/v1/feed` unless you also update Android or set `NEWS_API_BASE_URL` to include `/api`

### Phase 2 — Queue-backed ingest (2–3 weeks)

Goal: API stays fast during heavy fetch/AI work.

- Add **Redis + Celery + Celery Beat** to [`backend/docker-compose.yml`](backend/docker-compose.yml)
- Extract fetch jobs from APScheduler into workers:
  - `fetch_rss`, `fetch_provider`, `enrich_images`, `publish_articles`
- Introduce **`raw_articles`** table; workers write raw, publish step writes `articles`
- Retire in-process APScheduler from `main.py` once workers are stable
- Optional: **Redis cache** for top feed pages (TTL 60–120s)

### Phase 3 — Intelligence layer (2–4 weeks, gated on legal)

Goal: better stories, not just more volume.

- **Cluster service:** group same story across sources (embedding or SimHash on headline+summary)
- **AI service (optional):** Gemini for category/tags/“why it matters” — **only** for `MetadataOnly` or licensed-safe sources; keep publisher text for `LicensedSummary` feeds
- **Quality service:** clickbait heuristics, missing image, source trust score
- **Auto-publish rules** + `admin_actions` audit table; risky categories → `pending_review` status

### Phase 4 — Product loop (3–4 weeks)

Goal: personalization and ops.

- **`user_events`** API: `view`, `bookmark`, `hide`, `share` — app sends events (new Ktor calls)
- **Ranking service:** implement your weighted formula server-side; stop client overriding order
- **FCM** for breaking clusters (Android manifest + token registration)
- **Admin API** first (FastAPI routes + simple auth); Next.js dashboard can follow
- **Search:** Postgres full-text index first; Meilisearch only if search quality insufficient
- **Monitoring:** Sentry for API errors; Prometheus/Grafana when traffic justifies it

---

## What to defer (avoid over-engineering early)

- **Crawlers** beyond RSS/API — high legal/ops cost; RSS + licensed APIs are enough for MVP
- **Cloudflare R2/S3** — only needed when storing images/scraped HTML at scale (today: URL + proxy)
- **Full 14-service folder tree** — introduce packages as you split workers, not upfront
- **Full admin Next.js** before admin REST API exists
- **Replacing `/v1/*` paths** — no benefit to the app today

---

## API contract note (important)

The Android app hardcodes:

- `{baseUrl}/v1/feed`
- `{baseUrl}/v1/articles/{id}/image`

Your plan lists `GET /api/v1/feed`. Either:

1. Keep `/v1/*` on the server (recommended), or
2. Set `NEWS_API_BASE_URL=https://api.cubicalrants.cloud/api` in [`androidApp/build.gradle.kts`](androidApp/build.gradle.kts)

New endpoints (`/events/*`, admin) can use `/api/v1/...` without breaking the app.

---

## Legal / product caution

Your app today is built around **licensed headlines + brief summaries** from publishers. Adding **AI-generated summaries** for all articles may conflict with RSS/API terms. Phase 3 AI should be scoped:

- Enrich metadata (category, location, tags) broadly
- Generate summaries only where license mode allows (`MetadataOnly` or explicit API permission)

---

## Final recommendation

| Your proposal | Our recommendation |
|---------------|-------------------|
| Build backend first | **Yes** — backend is the product moat |
| FastAPI + PG + Redis + Celery + RSS + APIs | **Yes** — next meaningful upgrade |
| Gemini + admin + FCM + Meilisearch + Grafana | **Yes, but Phase 3–4** |
| 4-week full pipeline | **Optimistic for one person**; **8–12 weeks phased** is realistic |
| Greenfield `backend/app/` structure | **No** — evolve [`backend/api/`](backend/api/) incrementally |

**Best next commit (if you approve):** Phase 2 spike — Redis + Celery in Docker Compose, one `fetch_all_sources` worker, `raw_articles` table, keep `/v1/feed` unchanged.
