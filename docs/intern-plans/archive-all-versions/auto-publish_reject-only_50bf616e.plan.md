---
name: Auto-publish reject-only
overview: Make publishing fully automatic (no pending/approve gate), keep Reject for take-downs, and make the admin dashboard refresh live across key ops screens with a simple activity feed.
todos:
  - id: quality-auto
    content: "Change quality_service: publish unless hard-fail; hard-fail = auto-reject"
    status: pending
  - id: publish-pipeline
    content: "publish_service: published|rejected only; drain pending_review; log auto_reject"
    status: pending
  - id: admin-stats
    content: Expose rejected + recent admin actions for Overview activity
    status: pending
  - id: dashboard-reject-ui
    content: Remove Approve gate UI; Pending→Rejected; Reject/Republish on Articles
    status: pending
  - id: dashboard-realtime
    content: Poll key pages 10–15s; Overview activity + last-updated
    status: pending
isProject: false
---

# Auto-publish + reject-only + live dashboard

## Defaults (from your “ok”)

- **Publish almost everything automatically.** Hard technical failures (`invalid_url`, `short_headline`) are **auto-rejected** — not held for review.
- **No manual Approve gate.** You only Reject live articles you dislike.
- **Republish** stays available only for already-rejected articles (same backend approve endpoint, labeled “Republish” in UI).
- **Realtime = polling** (10–15s) on all key pages + an Overview activity panel. No SSE in this pass.

## How it works today (brief)

Ingest → quality score → either `published` or `pending_review` → admin Approve/Reject. Pending can also auto-publish after ~2h. Public feed only shows `published`.

## Target flow

```mermaid
flowchart TD
    ingest[Ingest] --> quality[Quality_score]
    quality -->|ok| published[published_live]
    quality -->|hard_fail| rejected[rejected_hidden]
    published -->|Admin_Reject| rejected
    rejected -->|Admin_Republish| published
```

## Backend changes

### 1. Quality rules — [`quality_service.py`](trusted-news/backend/api/quality_service.py)

- Treat score deductions (weak summary, missing image, clickbait, sensitive category) as ranking signals only — **do not block publish**.
- Hard fails only: `invalid_url`, `short_headline` → `auto_publish=False` and treat as auto-reject.
- Drop `needs_admin_review` reason.
- Keep `AUTO_PUBLISH_THRESHOLD` unused for gating (or set behavior so threshold never creates `pending_review`).

### 2. Publish pipeline — [`publish_service.py`](trusted-news/backend/api/publish_service.py)

- Set `publish_status` to `"published"` or `"rejected"` only — **never** `"pending_review"`.
- On auto-reject: write `AdminActionRow(action="auto_reject", actor="quality_service", note=reasons)`.
- Return counts as `{published, rejected}` (keep `pending_review: 0` in responses for a short compatibility window if callers expect the key).
- One-shot drain: at start of publish / via existing auto-approve path, flip any leftover `pending_review` → `published` (so the queue empties).
- Make [`auto_approve_stale_pending`](trusted-news/backend/api/publish_service.py) a no-op drain of remaining pending → published (then harmless if Celery still schedules it).

### 3. Admin API — [`admin_routes.py`](trusted-news/backend/api/admin_routes.py)

- Keep `POST .../reject` (take down live articles).
- Keep `POST .../approve` as **republish** for rejected items (no change required server-side).
- `GET .../articles/pending`: return empty / deprecate; dashboard will stop using it as a review queue.
- Stats in [`admin_service.py`](trusted-news/backend/api/admin_service.py): de-emphasize `pendingReview`; ensure `rejected` is visible; optionally add recent admin actions for the activity feed (`approve`/`reject`/`auto_reject`/`queued_review` last N).

## Dashboard changes ([`api-dashboard`](api-dashboard/))

### 4. Reject-only UI

- [`PendingPage.tsx`](api-dashboard/src/pages/PendingPage.tsx): remove or replace with a thin **Rejected** view (list rejected + Republish). Prefer replace: rename nav “Pending” → “Rejected”.
- [`ArticlesPage.tsx`](api-dashboard/src/pages/ArticlesPage.tsx): for `published` show **Reject** only; for `rejected` show **Republish**; remove Approve for pending.
- [`Layout.tsx`](api-dashboard/src/components/Layout.tsx): update nav label.
- [`DashboardPage.tsx`](api-dashboard/src/pages/DashboardPage.tsx): replace “Pending review” card with **Rejected** (and keep published / raw queue).

### 5. Realtime polling

Add a small shared `useIntervalRefresh(load, ms)` (or inline `setInterval`) to:

| Page | Interval |
|------|----------|
| Overview | 10s |
| Health | 15s (already) |
| Providers | 15s |
| Articles | 15s |
| Rejected | 15s |
| Ingest | 10s |
| System | 20s |

Show a subtle “Updated just now” / last-refresh timestamp on Overview.

### 6. Dashboard additions (this pass)

On Overview only:

- **Live activity list** (last ~20): ingest summary, new publishes, auto-rejects, admin rejects — from existing dashboard payload + new recent-actions field if needed.
- Clear status chips: Published (24h), Rejected (24h), Raw queue, Last ingest OK/fail.

Not in this pass: SSE/WebSockets, charts library, Celery task progress UI, RBAC.

## Migration of existing pending

On deploy / first publish run: all current `pending_review` rows → `published` so nothing sits waiting for Approve.

## Files touched (expected)

- [`trusted-news/backend/api/quality_service.py`](trusted-news/backend/api/quality_service.py)
- [`trusted-news/backend/api/publish_service.py`](trusted-news/backend/api/publish_service.py)
- [`trusted-news/backend/api/admin_service.py`](trusted-news/backend/api/admin_service.py) (stats + recent actions)
- [`trusted-news/backend/api/admin_routes.py`](trusted-news/backend/api/admin_routes.py) (light touch if pending endpoint adjusted)
- [`api-dashboard/src/pages/PendingPage.tsx`](api-dashboard/src/pages/PendingPage.tsx) → Rejected
- [`api-dashboard/src/pages/ArticlesPage.tsx`](api-dashboard/src/pages/ArticlesPage.tsx)
- [`api-dashboard/src/pages/DashboardPage.tsx`](api-dashboard/src/pages/DashboardPage.tsx)
- [`api-dashboard/src/components/Layout.tsx`](api-dashboard/src/components/Layout.tsx)
- Polling on Ingest / System / Articles pages
- Minor ingest status key compatibility if `pending_review` count is referenced

## What you will do after this ships

1. Open `/admin` — Overview should tick every ~10s.
2. New articles appear as **Published** without Approve.
3. Open Articles → **Reject** anything you dislike (drops from public feed).
4. Open Rejected → **Republish** if you change your mind.
