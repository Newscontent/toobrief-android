---
name: Realtime Ops Cockpit
overview: Build an MVP live Ops + Growth cockpit on the existing admin dashboard by surfacing data already stored (devices, events, impressions, providers, ingest, push), adding one-click fix actions for common failures, and faster live refresh—without waiting on Play Console for “downloads.”
todos:
  - id: device-created-at
    content: Add device_tokens.created_at + register path; backfill for new-device stats
    status: completed
  - id: cockpit-api
    content: Implement GET /admin/cockpit + provider enable/disable + job enqueue endpoints
    status: completed
  - id: analytics-series
    content: Add 14d new-devices/DAU + impression aggregates to analytics helpers
    status: completed
  - id: cockpit-ui
    content: Rebuild Overview as live Cockpit (5s poll) with action buttons + analytics refresh
    status: completed
  - id: deploy-verify
    content: Rebuild admin-ui into API image, redeploy, verify cockpit + one-click actions
    status: completed
isProject: false
---

# Realtime Ops + Growth Cockpit (MVP)

## What you can and cannot get

**We can automate from data you already own:** registered devices (proxy for installs/opens), DAU/WAU, engagement (views/shares/bookmarks), feed scroll/dwell, push send health, ingest/provider status, and one-click ops actions.

**True Play Store “who downloaded the app”** (Store listing installs, country attribution) is **not** in this backend today. MVP uses **first `device_tokens` registration** as “new devices.” Full Play install charts stay in [Play Console](https://play.google.com/console) unless you later add Play Developer API (separate, needs Google Cloud linkage).

## Target architecture

```mermaid
flowchart LR
  App[Android app] -->|register device + events + impressions| API[API]
  API --> DB[(Postgres)]
  Beat[Celery beat] -->|ingest publish rank| API
  Dash[Admin SPA] -->|poll 5s critical endpoints| AdminAPI["/api/v1/admin/*"]
  AdminAPI --> DB
  AdminAPI -->|enqueue fix jobs| Celery[Celery worker]
```

Keep **HTTP polling** (already used every 12s via [`useIntervalRefresh`](api-dashboard/src/hooks/useIntervalRefresh.ts)) at **5s** for the cockpit—no WebSocket dependency for MVP. Add SSE later only if needed.

## Backend: one cockpit payload + actions

Extend admin API in [`admin_routes.py`](trusted-news/backend/api/admin_routes.py) / [`admin_service.py`](trusted-news/backend/api/admin_service.py) / [`admin_ops.py`](trusted-news/backend/api/admin_ops.py):

**1. `GET /api/v1/admin/cockpit`** — single snapshot for the live home page:

- **Ops:** Postgres/Redis/Celery/FCM flags, ingest age + last error, failing/disabled providers count, raw queue depth, last push send time + device count
- **Growth (from existing tables):**
  - `devicesTotal`, `newDevices24h` / `7d` (from `device_tokens.updated_at` first-seen approximation: treat rows whose `updated_at` equals first write if no `created_at`; prefer adding `created_at_epoch_millis` column on `device_tokens` once for accurate “new install”)
  - `dau` / `wau` = distinct `device_id` in `user_events` last 24h / 7d
  - event breakdown last 24h (`view`, `share`, …)
  - top articles last 24h (join `user_events` → articles)
- **Attention list:** auto-disabled providers, ingest stale (>30m), FCM off, celery workers = 0

**2. One-click actions** (enqueue existing Celery / admin ops; no SSH):

| Action | Endpoint | Behavior |
|--------|----------|----------|
| Run ingest | existing `POST /ingest/run` | already works |
| Re-enable provider | `POST /providers/{name}/enable` | clear auto-disable + set enabled |
| Disable provider | `POST /providers/{name}/disable` | stop bad keys from wasting quota |
| Send test push | wrap existing notify | title/body fixed “TooBrief test” to registered devices |
| Publish pending raw | `POST /jobs/publish-pending` | enqueue `publish_pending_raw` |
| Recompute rankings | `POST /jobs/recompute-rankings` | enqueue existing task |

Log each action into `admin_actions` (already used for approve/reject).

**3. Enrich analytics** (keep `/analytics` but feed from same helpers):

- Daily new-devices and DAU series (last 14 days) from `device_tokens` + `user_events`
- Surface unused [`feed_impressions`](trusted-news/backend/api/models.py) aggregates: avg dwell, impressions/day

**4. Small schema fix for “new installs”:** add nullable `created_at_epoch_millis` on `device_tokens`; set on insert in device register path in [`main.py`](trusted-news/backend/api/main.py). Backfill `created_at = updated_at` for existing rows.

## Frontend: Ops Cockpit as home

In [`api-dashboard`](api-dashboard/src):

1. Replace Overview with **Cockpit** page: status strip (green/amber/red) + growth cards + attention list with action buttons + recent send/ingest.
2. Poll `GET /cockpit` every **5s**.
3. Wire Providers page enable/disable buttons to new endpoints.
4. Make Analytics refresh every 30s; add 14-day sparkline-style simple tables (no new chart library).
5. Fix known bugs while touching Overview: pending-page copy vs `pending_review`; return `recentActions` if Overview still expects it.

Rebuild via existing [`scripts/build-api-image.sh`](trusted-news/backend/scripts/build-api-image.sh) and redeploy API.

## Explicitly out of MVP (later)

- Play Console / App Store download & revenue APIs
- WebSockets / Firebase Analytics bigquery export
- Full Celery Flower UI
- Per-user PII identity (we stay on anonymous `device_id`)

## Success criteria

- From Admin alone: see FCM/ingest/providers/devices/DAU live, re-enable a disabled provider, run ingest, send test push, see new-device and engagement counts without SSH.
- No new npm/Python dependencies.
