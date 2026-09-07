---
name: Web Admin Dashboard
overview: Yes — a web admin dashboard is feasible and fits the current architecture. Build a browser-based admin UI served from the FastAPI backend, backed by new read/control APIs over existing Postgres data, with proper login (JWT) instead of pasting API keys in the UI.
todos:
  - id: admin-auth
    content: Add admin_auth.py with bcrypt password check + JWT httpOnly cookie login/logout
    status: completed
  - id: admin-apis
    content: Add admin_service.py and /api/v1/admin/* stats, articles list, sources, ingest, analytics endpoints
    status: completed
  - id: admin-ui
    content: Create backend/admin-ui Vite+React app with Login, Dashboard, Articles, Pending, Sources, Ingest, Notifications screens
    status: completed
  - id: static-serve
    content: Mount built admin UI at /admin in FastAPI; multi-stage Docker build
    status: completed
  - id: caddy-deploy
    content: Add admin.cubicalrants.cloud to Caddyfile; document ADMIN_USERNAME/PASSWORD in .env.example
    status: completed
isProject: false
---

# Web Admin Dashboard Plan

## Is it possible?

**Yes.** The backend already has the data model and partial admin controls; what is missing is a **web UI** and **read/stats APIs**. The Android news app stays unchanged for normal users.

```mermaid
flowchart LR
  AdminBrowser[Admin browser]
  Caddy[Caddy reverse proxy]
  API[FastAPI backend]
  DB[(Postgres)]
  Redis[(Redis)]
  Worker[Celery worker]

  AdminBrowser -->|"admin.cubicalrants.cloud"| Caddy
  Caddy --> API
  API --> DB
  API --> Redis
  API -->|"trigger ingest"| Worker
```

## Current state (what exists)

| Area | Status |
|------|--------|
| Admin article actions | [`POST /api/v1/admin/articles/{id}/approve\|reject\|boost`](backend/api/main.py) |
| Pending review list | [`GET /api/v1/admin/articles/pending`](backend/api/main.py) |
| Push notifications | [`POST /api/v1/admin/notifications/send`](backend/api/main.py) |
| Auth | `X-API-Key` header only (`ADMIN_API_KEY`) — fine for scripts, not for a login UI |
| Data tables | `articles`, `sources`, `api_usage`, `raw_articles`, `user_events`, `device_tokens`, `notifications`, `admin_actions` in [`backend/api/models.py`](backend/api/models.py) |
| Admin web UI | **None** |

## Recommended approach

**Web dashboard served by the backend** (your choice), not inside the Android app.

- URL: `https://admin.cubicalrants.cloud` (new Caddy vhost) or `https://api.cubicalrants.cloud/admin`
- Stack: small **Vite + React** app in [`backend/admin-ui/`](backend/admin-ui/) → build output copied to [`backend/api/static/admin/`](backend/api/static/admin/)
- FastAPI mounts static files + `GET /admin/*` SPA fallback
- **JWT login** (`POST /api/v1/admin/login`) using env credentials — keeps secrets off the client after login

### Why not API-key-only login in the browser?

Storing `ADMIN_API_KEY` in `sessionStorage` works for a quick hack but is weak (XSS steals full admin access). A short-lived JWT in an **httpOnly cookie** is the right pattern for a web admin.

## Phase 1 — Backend admin APIs (foundation)

Add [`backend/api/admin_service.py`](backend/api/admin_service.py) for aggregated queries and [`backend/api/admin_auth.py`](backend/api/admin_auth.py) for login/JWT.

**New env vars** in [`backend/.env.example`](backend/.env.example):

```env
ADMIN_USERNAME=admin
ADMIN_PASSWORD_HASH=...   # bcrypt hash, not plaintext
ADMIN_JWT_SECRET=...
ADMIN_SESSION_HOURS=12
```

**New endpoints** (all behind JWT or existing `require_admin_key`):

| Endpoint | Purpose |
|----------|---------|
| `POST /api/v1/admin/login` | Username/password → JWT cookie |
| `POST /api/v1/admin/logout` | Clear session |
| `GET /api/v1/admin/me` | Verify session |
| `GET /api/v1/admin/dashboard` | Overview stats (single payload for home screen) |
| `GET /api/v1/admin/articles` | Paginated list + filters (`publish_status`, category, search) |
| `GET /api/v1/admin/sources` | All sources + health (enabled, errors, last success) |
| `PATCH /api/v1/admin/sources/{id}` | Enable/disable, adjust `trust_score` |
| `GET /api/v1/admin/ingest` | Ingest status from Redis + last `api_usage` rows |
| `POST /api/v1/admin/ingest/run` | Trigger Celery `tasks.run_ingest` |
| `GET /api/v1/admin/analytics` | Event counts, top categories, device count |
| `GET /api/v1/admin/notifications` | Recent notification log |

Reuse existing write endpoints for approve/reject/boost/send notification.

**Dashboard stats payload** (example fields):

- Article counts by `publish_status` (published / pending_review / rejected)
- Articles added last 24h / 7d
- Raw queue size (`raw_articles` where `processed=false`)
- Active devices (`device_tokens` count)
- Events last 24h (views, shares, bookmarks)
- Source health summary (ok vs failing providers)
- Ingest last run (from [`ingest_status.py`](backend/api/ingest_status.py))
- NVIDIA/API provider usage from `api_usage`

## Phase 2 — Admin web UI

Build [`backend/admin-ui/`](backend/admin-ui/) with these screens:

1. **Login** — email/username + password
2. **Dashboard** — cards + simple charts (article volume, ingest health, events)
3. **Articles** — searchable table; inline approve / reject / boost
4. **Pending review** — queue using existing pending API
5. **Sources** — toggle providers, view errors and trust scores
6. **Ingest** — last run stats + “Run ingest now” button
7. **Analytics** — views/shares/bookmarks, top categories
8. **Notifications** — compose and send breaking push

UI style: clean dark/light admin layout (no changes to the Android news UI). Use the existing API base URL; no new Android build required.

## Phase 3 — Deploy and secure

Update [`backend/Caddyfile`](backend/Caddyfile):

```
admin.cubicalrants.cloud {
  reverse_proxy api:8000
}
```

Optional hardening:

- IP allowlist in Caddy for admin subdomain
- Stricter rate limit on `/api/v1/admin/login`
- `SENTRY_DSN` for admin errors

**Docker**: add admin UI build step to [`backend/api/Dockerfile`](backend/api/Dockerfile) (multi-stage: `npm run build` → copy `dist/` to `static/admin/`).

## What you do NOT need to change

- **Android app UI** — no admin screens in the consumer app
- **News feed contract** — `/v1/feed` unchanged
- **Separate GitHub repo** — add `backend/admin-ui/` to existing [`trusted-news`](https://github.com/Newscontent/toobrief-android) monorepo

## Effort estimate

| Phase | Scope | Time |
|-------|-------|------|
| Phase 1 | Admin APIs + JWT auth | ~1–2 days |
| Phase 2 | Web UI (7 screens) | ~2–3 days |
| Phase 3 | Docker + Caddy + deploy | ~0.5 day |

**MVP (ship first):** Login + Dashboard + Pending articles + Sources + manual ingest (~2 days).

## Out of scope for v1 (can add later)

- Multi-admin user accounts / roles in DB
- Firebase Google login for admins (can replace password login later)
- Editing article text in UI (headline/summary) — v1 is moderation + stats + controls only
- Full mobile admin panel inside Android app

## Success criteria

- Admin can log in at `admin.cubicalrants.cloud` without touching API keys manually
- Dashboard shows live stats from production DB
- Admin can approve/reject pending articles and trigger ingest from the browser
- Normal app users see no admin UI
