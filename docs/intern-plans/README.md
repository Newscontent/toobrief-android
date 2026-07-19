# Intern plans archive

Product and engineering plans built for EyeNewz / trusted-news. Start here before diving into code.

## How to use

1. Read this index top-to-bottom for context.
2. Open the matching `.md` plan for the area you are working on.
3. Full Cursor plan history (including older draft versions) is under `archive-all-versions/`.

## Plans (latest version of each)

- [Auto-publish + reject-only + live dashboard](./auto-publish_reject-only.md) — `auto-publish_reject-only`
  - Make publishing fully automatic (no pending/approve gate), keep Reject for take-downs, and make the admin dashboard refresh live across key ops screens with a simple activity feed.
- [EyeNewz Inshorts-Style Landing Page](./eyenewz_landing_page.md) — `eyenewz_landing_page`
  - Build an Inshorts-inspired static marketing site for EyeNewz at eyenewz.com using HTML/CSS in this repo, served by the existing nginx setup with a simple deploy script (same pattern as legal pages).
- [Fresh feed, sharp images, real categories + product roadmap](./fresh_feed_product_lanes.md) — `fresh_feed_product_lanes`
  - Fix the three concrete app problems first (stale refresh, blurry/slow images, category-specific feeds), then outline a phased product strategy so EyeNewz becomes an anti–brain-rot learning feed for exam aspirants, tech/AI readers, and curious youth—without cloning Inshorts or illegally scraping Instagram.
- [EyeNewz news pipeline vs Inshorts + adding News18](./news18_ingest_path.md) — `news18_ingest_path`
  - EyeNewz already runs an Inshorts-like aggregator pipeline (RSS/APIs → clean → dedupe/cluster → 60-word summary → quality gate → ranked feed). News18 is not configured today; we will add it via RSS sources plus a GNews domain fallback because News18 RSS currently returns 403 from the VPS.
- [News APIs for EyeNewz — can you use them?](./news_api_go-no-go.md) — `news_api_go-no-go`
  - "Assessment of which news APIs you can use in EyeNewz as a public consumer app: what you already run, what is safe only with paid/commercial terms, and what should stay discovery-only (not free republication of publisher text/images)."
- [Production News Ingestion & Ranking Pipeline](./news_pipeline_ranking.md) — `news_pipeline_ranking`
  - "Trusted News already has ~70% of a production news pipeline (Celery ingest, dedup, clustering, heuristic ranking, Redis cache, cursor-based feed API). This plan closes the remaining gaps to match an Inshorts-style architecture: faster ingestion, stronger dedup/diversity, richer scoring, true infinite feed on Android, server-side personalization, production image handling, and optional in-feed video via Media3."
- [Powerful EyeNewz Admin Dashboard](./powerful_admin_dashboard.md) — `powerful_admin_dashboard`
  - "Turn EyeNewz admin into a real ops panel: fix rate-limit 429s on admin, add live health/provider failure APIs, and upgrade the React dashboard (api-dashboard) with light/dark mode, Health + Providers pages, and usable (non-JSON-dump) screens — then rebuild and deploy to admin.eyenewz.com."
- [Production Backend Architecture — Assessment and Phased Plan](./production_backend_evolution.md) — `production_backend_evolution`
  - Your architecture plan is sound and achievable, but it should be treated as a phased evolution of the existing FastAPI monolith—not a greenfield rewrite. Roughly 40% of “Week 1–2” is already live; the highest-value next steps are queue-backed ingest, better dedup/clustering, and analytics—while deferring admin dashboard, Meilisearch, and full AI until legal/ops are ready.
- [Realtime Ops + Growth Cockpit (MVP)](./realtime_ops_cockpit.md) — `realtime_ops_cockpit`
  - Build an MVP live Ops + Growth cockpit on the existing admin dashboard by surfacing data already stored (devices, events, impressions, providers, ingest, push), adding one-click fix actions for common failures, and faster live refresh—without waiting on Play Console for “downloads.”
- [In-feed share postcards (Inshorts-style)](./share_postcard_cards.md) — `share_postcard_cards`
  - "Recommend an Inshorts-style in-feed share postcard: design creatives outside the app, upload via admin dashboard, insert between articles, and share a Play Store / website link with UTM campaign tags — no referral codes."
- [Web Admin Dashboard Plan](./web_admin_dashboard.md) — `web_admin_dashboard`
  - Yes — a web admin dashboard is feasible and fits the current architecture. Build a browser-based admin UI served from the FastAPI backend, backed by new read/control APIs over existing Postgres data, with proper login (JWT) instead of pasting API keys in the UI.

## Suggested reading order for new interns

1. `production_backend_evolution` — how the backend is structured
2. `web_admin_dashboard` / `powerful_admin_dashboard` — admin UI
3. `news_pipeline_ranking` / `fresh_feed_product_lanes` — feed & ranking
4. `news_api_go-no-go` / `news18_ingest_path` — ingest providers
5. `auto-publish_reject-only` — publish/reject flow
6. `share_postcard_cards` — in-feed postcards
7. `eyenewz_landing_page` — marketing site
8. `realtime_ops_cockpit` — live Ops + Growth cockpit (current)

_Synced from Cursor plans. Latest unique plans: 11. Archive copies: 22._
