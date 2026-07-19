---
name: Auto-publish reject-only
overview: Make publishing fully automatic (no manual Approve), keep Reject as take-down for live articles, auto-reject only hard quality failures, and make the admin dashboard feel realtime via short-interval polling across key pages plus a live activity strip on Overview.
todos:
  - id: quality-auto
    content: "Change quality_service: hard-fail auto-reject; everything else auto-publish; no pending_review"
    status: completed
  - id: publish-pipeline
    content: Update publish_service status assignment + migrate existing pending_review rows
    status: completed
  - id: admin-api
    content: Keep reject; treat approve as restore; expose recent auto-rejects / actions for Overview
    status: completed
  - id: dashboard-ux
    content: Reject/Restore UI; rename Pending; remove approve-as-gate
    status: completed
  - id: dashboard-poll
    content: 12s polling on key pages + Updated indicator + Overview live activity strip
    status: completed
isProject: false
---

# Auto-publish + reject-only + live dashboard

## Recommendation (locked in)

| Decision | Choice | Why |
|----------|--------|-----|
| Bad articles | **Auto-publish good; auto-reject hard failures** (invalid URL / short headline) | Broken items should never hit the feed; everything else goes live so you only Reject when you dislike it |
| Realtime | **Poll every ~10–15s on key pages** + activity strip on Overview | Matches existing stack (no WebSocket/SSE), gives near-live ops view with low risk; SSE later if needed |

Sensitive / clickbait / weak summary / missing image will **auto-publish** (no pending queue). You take them down with Reject.

---

## How it works today vs after

```mermaid
flowchart TD
    ingest[Ingest] --> quality[Quality_score]
    quality -->|hard_fail| autoReject[rejected_auto]
    quality -->|everything_else| published[published_live]
    published -->|you_dislike| manualReject[rejected_by_admin]
```

- Remove the **Approve** gate and `pending_review` path for new articles.
- Keep **Reject** on published (and rejected) articles so you can take content down anytime.
- Existing `pending_review` rows: one-time migrate to `published` (except hard-fail reasons → `rejected`).

---

## Backend changes

1. **[`quality_service.py`](trusted-news/backend/api/quality_service.py)**  
   - Hard fails (`invalid_url`, `short_headline`) → `auto_publish=False` and treat as auto-reject.  
   - All other scores → `auto_publish=True` (effectively always publish unless hard-fail).  
   - Drop `needs_admin_review` / sensitive-category blocking of auto-publish.

2. **[`publish_service.py`](trusted-news/backend/api/publish_service.py)**  
   - Set `publish_status` to `published` or `rejected` only (no `pending_review`).  
   - Log `AdminActionRow` as `auto_reject` (with reasons) or skip `queued_review`.  
   - Stop relying on `auto_approve_stale_pending` for new flow; keep the function harmless or no-op when queue is empty.  
   - Add a small migration helper / startup one-shot: flush existing `pending_review` → `published` (or `rejected` if hard-fail reasons in last `queued_review` action).

3. **[`admin_routes.py`](trusted-news/backend/api/admin_routes.py)**  
   - Keep `POST .../reject` (primary moderation action).  
   - Keep `POST .../approve` only as **un-reject / restore** (rejected → published), not as a review gate. Rename UI label to “Restore”, not “Approve”.  
   - Pending endpoint can return empty or be removed from nav; prefer repurposing Pending page into a **Recent auto-rejects** list (articles rejected by quality).

4. **Env defaults** (docs / `.env.example` if present): document that `AUTO_PUBLISH_MODE` / threshold no longer create a review queue; hard-fail list is the only gate.

---

## Dashboard changes ([`api-dashboard`](api-dashboard/))

1. **Reject-only UX**  
   - [`PendingPage.tsx`](api-dashboard/src/pages/PendingPage.tsx) / [`ArticlesPage.tsx`](api-dashboard/src/pages/ArticlesPage.tsx): remove Approve as the primary action; **Reject** on live articles; **Restore** on rejected.  
   - Nav: rename Pending → **Auto-rejects** (or drop if empty and show rejects under Articles filter).  
   - Overview counts: emphasize published / rejected / last 24h; de-emphasize pending.

2. **Realtime (polling)**  
   - Shared `useIntervalRefresh(load, 12000)` (or inline `setInterval`) on: Overview, Health, Providers, Articles, Auto-rejects, Ingest, System.  
   - Show a small “Updated Xs ago” indicator in layout or per page.  
   - Overview: **Live activity** strip (last ~15 items) combining recent articles + recent admin/auto reject actions from existing dashboard payload (extend [`get_dashboard_stats`](trusted-news/backend/api/admin_service.py) with `recent_actions` if not already there).

3. **What else to add (in this pass, small)**  
   - Raw queue depth + last ingest outcome already on Overview — keep and refresh live.  
   - On Articles list: clear status badges + one-click Reject/Restore.  
   - Do **not** add SSE, charts, or RBAC in this pass.

---

## Out of scope (later)

- SSE/WebSocket event stream  
- Celery task progress UI  
- Time-series analytics charts  
- Slack/email alerts  

---

## Verification

- Ingest a normal article → appears as `published` with no pending step.  
- Article with invalid URL / tiny headline → `rejected` + visible under Auto-rejects.  
- Reject a live article → disappears from public feed; Restore brings it back.  
- Dashboard pages refresh ~every 12s without manual reload.
