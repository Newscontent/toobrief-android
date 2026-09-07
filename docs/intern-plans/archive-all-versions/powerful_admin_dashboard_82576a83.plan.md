---
name: Powerful admin dashboard
overview: "Turn TooBrief admin into a real ops panel: fix rate-limit 429s on admin, add live health/provider failure APIs, and upgrade the React dashboard (api-dashboard) with light/dark mode, Health + Providers pages, and usable (non-JSON-dump) screens — then rebuild and deploy to admin.toobrief.com."
todos:
  - id: restore-backend-wt
    content: Restore deleted backend files from git if needed; exempt admin from rate limit + login throttle
    status: completed
  - id: admin-health-apis
    content: Add GET /admin/health, /providers, /providers/failures, /system using Postgres/Redis/Celery/api_usage
    status: completed
  - id: dashboard-ui-theme
    content: "Clone api-dashboard: light/dark theme, shell polish, friendly API errors"
    status: in_progress
  - id: dashboard-ui-pages
    content: Build Overview/Health/Providers; replace Ingest/Analytics JSON dumps; article pagination; show news images on Articles/Pending/Overview
    status: pending
  - id: article-images-admin
    content: Ensure admin article APIs return imageUrl (hosted PUBLIC_API_BASE_URL when set); UI thumbnails with fallback placeholder
    status: pending
  - id: deploy-verify
    content: Push both repos, rebuild API image, nginx / → /admin, verify no 429 and live health
    status: pending
isProject: false
---

# Powerful TooBrief Admin Dashboard

## How the dashboard works (today → after)

```mermaid
flowchart TB
  browser[Browser admin.toobrief.com/admin]
  nginx[Host nginx]
  spa[React SPA static/admin]
  api[FastAPI /api/v1/admin]
  db[(Postgres)]
  redis[(Redis)]
  celery[Celery worker and beat]
  providers[RSS and news APIs]

  browser --> nginx --> spa
  browser --> nginx --> api
  api --> db
  api --> redis
  api -->|"POST ingest/run"| celery
  celery --> providers
  celery --> db
  celery --> redis
```

1. Open **https://admin.toobrief.com/admin** → login (`ADMIN_USERNAME` + password).
2. Server sets HttpOnly JWT cookie `admin_session`.
3. SPA calls `/api/v1/admin/*` with credentials; backend reads Postgres/Redis/Celery state.
4. **Ingest** is kicked from UI → Celery task → providers → articles/sources/api_usage updated.
5. Docker bakes UI from [Newscontent/api-dashboard](https://github.com/Newscontent/api-dashboard) into the API image (`Dockerfile` admin-ui-builder stage).

---

## Problems to fix first

| Issue | Fix |
|-------|-----|
| **Rate limit exceeded** on admin | Exempt `/api/v1/admin/*` and `/admin` static from global limiter in [`backend/api/main.py`](trusted-news/backend/api/main.py); keep a **stricter login-only** limit (e.g. 20/min) to stop brute force |
| Raw JSON / thin UI | Replace dump panels with real tables, charts, status badges |
| No Health page | New backend ops endpoints + Health UI |
| Provider failures buried | Aggregate `api_usage` + sources into Providers page |
| Dark-only | Theme tokens + light/dark toggle (persist `localStorage`) |
| Working tree may have deleted backend files | Restore from `git checkout HEAD -- backend/` before coding |

---

## Backend (trusted-news) — real ops APIs

**A. Rate limit** — in `RateLimitMiddleware`:
- Skip: path starts with `/api/v1/admin/` (except apply separate bucket for `/api/v1/admin/login`)
- Skip: path starts with `/admin`
- Keep public `/v1/*` at `RATE_LIMIT_PER_MINUTE`

**B. New/extended endpoints** (all admin-auth):

| Endpoint | Purpose |
|----------|---------|
| `GET /api/v1/admin/health` | Full ops health: Postgres, Redis ping, Celery workers (inspect ping), ingest freshness (last success age), FCM configured?, article count, degraded reasons |
| `GET /api/v1/admin/providers` | Per provider (rss + newsdata/gnews/…): enabled, key present, last success/fail, error_count, success rate 1h/24h, last error message, auto-disabled? |
| `GET /api/v1/admin/providers/failures` | Paginated failed `api_usage` rows with filters |
| `GET /api/v1/admin/system` | Compose-style snapshot: env flags (USE_CELERY, PUBLIC_API_BASE_URL set?), queue hint (pending raw count), beat last ingest lag |

Reuse existing: `ingest_status`, `api_usage` table, `source_service` error counts, `/health` DB probe. Extend Celery inspect via broker when available; if Celery down, report `celery: down` clearly (not silent).

**C. Harden dashboard payload** — ensure `GET /dashboard` always returns typed fields the UI needs (including `recentApiUsage`, failing sources list with names).

**D. Article images for admin** — ensure `GET /api/v1/admin/articles` and pending payloads include `imageUrl` / `thumbnailUrl` rewritten to hosted URLs when `PUBLIC_API_BASE_URL` is set (same helper as public feed). Prefer public `/v1/articles/{id}/image` so `<img src>` works without auth headers.

---

## Frontend (api-dashboard repo)

Work in a local clone of `Newscontent/api-dashboard` (VPS already has `/tmp/api-dashboard`; prefer `/opt/trusted-news/api-dashboard`).

**Theme:** CSS variables for light + dark; toggle in header; default follow `prefers-color-scheme`, override in `localStorage`.

**Nav / pages (powerful panel):**

| Page | What you see |
|------|----------------|
| **Overview** | Live KPI cards, ingest freshness, failing sources, recent failures, **recent articles with thumbnails** |
| **Health** | Dependency grid (API/DB/Redis/Celery/Ingest/FCM) green/amber/red + last check time; auto-refresh ~15s |
| **Providers** | Table of each news API + RSS: status, success rate, last error |
| **Sources** | Enable/trust + `error_count` / last error |
| **Ingest** | Human status (not raw JSON): last run, counts, errors, Run now |
| **Articles / Pending** | **News image thumbnail** + headline + publisher + status; approve/reject/boost; pagination; broken-image placeholder |
| **Analytics** | Charts/tables (not JSON dump) |
| **Notifications** | Send + history; FCM disabled state clear |
| **System** | Config/flags + public `/health` link |

**Article images UX:**
- Thumbnail (~72–96px) beside each article in list/queue
- Optional larger preview on expand
- `onError` → brand placeholder
- Lazy-load (`loading="lazy"`)

**UX polish:** error toasts (401/429/5xx), loading skeletons, empty states, loaded fonts.
---

## Deploy path

1. Push `api-dashboard` changes to `main`.
2. Restore/fix `trusted-news` backend rate-limit + new admin routes; push.
3. On VPS: `docker compose build api && docker compose up -d api` (rebuild pulls dashboard).
4. Verify: login → Health all green (or honest red) → Providers load → hammer refresh without 429 → light/dark toggle.

Also: nginx redirect `admin.toobrief.com/` → `/admin` so root is not 404.

---

## Out of scope (this pass)

- Rewriting Android app
- Adding new news API providers (NewsAPI.ai etc.)
- Full Prometheus/Grafana stack (HTTP health + DB history is enough for v1 ops panel)
- Changing admin password flow beyond what exists

---

## Success criteria

- Admin never shows **Rate limit exceeded** during normal use (login still protected).
- Health page reflects **real** DB/Redis/Celery/ingest state.
- Providers page shows **which API is failing** and last error.
- **Articles / Pending / Overview show news images** (thumbnails) with placeholders when missing.
- Light and dark mode both usable.
- Ingest/Analytics are operator UIs, not JSON consoles.
- Live at https://admin.toobrief.com/admin after rebuild.
