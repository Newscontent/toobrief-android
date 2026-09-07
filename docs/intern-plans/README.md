# Intern plans archive

Product and engineering plans built for **TooBrief / trusted-news**. Start here before diving into code.

## How to use

1. Read this index top-to-bottom for context.
2. Open the matching `.md` plan for the area you are working on.
3. Full Cursor plan history (including older draft versions) is under [`archive-all-versions/`](./archive-all-versions/).

Folder: [`docs/intern-plans/`](./)

---

## Suggested reading order for new interns

1. [`trusted_news_v1`](./trusted_news_v1.md) — original V1 product slice
2. [`production_backend_evolution`](./production_backend_evolution.md) — how the backend is structured
3. [`web_admin_dashboard`](./web_admin_dashboard.md) / [`powerful_admin_dashboard`](./powerful_admin_dashboard.md) — admin UI
4. [`news_pipeline_ranking`](./news_pipeline_ranking.md) / [`fresh_feed_product_lanes`](./fresh_feed_product_lanes.md) — feed & ranking
5. [`news_api_go-no-go`](./news_api_go-no-go.md) / [`news18_ingest_path`](./news18_ingest_path.md) — ingest providers
6. [`world-class_news_app`](./world-class_news_app.md) / [`world_ui_plan`](./world_ui_plan.md) — product + UI direction
7. [`toobrief_impact_roadmap`](./toobrief_impact_roadmap.md) / [`unique_feed_swipe`](./unique_feed_swipe.md) — differentiation & growth
8. [`daily_ritual_streaks`](./daily_ritual_streaks.md) — login-gated Daily Ritual
9. [`share_postcard_cards`](./share_postcard_cards.md) — in-feed share postcards
10. [`bigpicture_fcm_notifications`](./bigpicture_fcm_notifications.md) / [`notification_allow_prompt`](./notification_allow_prompt.md) — push notifications
11. [`realtime_ops_cockpit`](./realtime_ops_cockpit.md) — live Ops + Growth cockpit

---

## Plans (latest version of each)

### Product & roadmap

- [Trusted News V1 Plan](./trusted_news_v1.md) — `trusted_news_v1`  
  Privacy-first Android news app: tech feed, offline, source transparency, personalization foundations.
- [World-Class News App — Product & Engineering Plan](./world-class_news_app.md) — `world-class_news_app`  
  Media/feed reliability, redesign from mockups, mobile/tablet, growth toward revenue.
- [World-Class News App UI Plan](./world_ui_plan.md) — `world_ui_plan`  
  Staged Compose UI modernization for phone and tablet.
- [TooBrief: World-class differentiation & impact roadmap](./toobrief_impact_roadmap.md) — `toobrief_impact_roadmap`  
  Differentiate from Inshorts; Mind Fuel / learning-feed product path.
- [TooBrief 90-day plan: beat Inshorts + AI habit](./unique_feed_swipe.md) — `unique_feed_swipe`  
  90-day habit/growth plan (AI-for-everyone, free monetization path).
- [Pulse Feed: 2050 Viral News Overhaul](./viral_pulse_news_overhaul.md) — `viral_pulse_news_overhaul`  
  High-engagement mixed media “Pulse Feed” concept.
- [TooBrief vs Inshorts — feature gap](./inshorts_feature_gap.md) — `inshorts_feature_gap`  
  What we have vs Inshorts marketing feature list.
- [TooBrief Inshorts-Style Landing Page](./toobrief_landing_page.md) — `toobrief_landing_page`  
  Static marketing site at toobrief.com (HTML/CSS + nginx).

### Feed, media & UX

- [Fresh feed, sharp images, real categories + product roadmap](./fresh_feed_product_lanes.md) — `fresh_feed_product_lanes`  
  Fix stale refresh, blurry images, category feeds; then phased learning-feed strategy.
- [How Inshorts Gets Images and Videos on Posts](./inshorts_media_explainer.md) — `inshorts_media_explainer`  
  Image/video patterns and how this repo implements them.
- [Fix share, images, video, Google Sign-In, CTA](./fix_share_media_auth.md) — `fix_share_media_auth`  
  Share sheet, heroes, YouTube 153, Sign-In, Open original CTA.
- [TooBrief Daily Ritual (login-gated streaks)](./daily_ritual_streaks.md) — `daily_ritual_streaks`  
  Daily reading streak / ritual flow (welcome, dashboard, ritual mode).
- [In-feed share postcards (Inshorts-style)](./share_postcard_cards.md) — `share_postcard_cards`  
  Admin-uploaded postcards with Play Store / site share + UTM.

### Backend, ingest & admin

- [Production Backend Architecture — Assessment and Phased Plan](./production_backend_evolution.md) — `production_backend_evolution`  
  Evolve the FastAPI monolith (queue ingest, dedup, analytics) without a greenfield rewrite.
- [Production News Ingestion & Ranking Pipeline](./news_pipeline_ranking.md) — `news_pipeline_ranking`  
  Close gaps vs Inshorts-style pipeline: ingest, diversity, ranking, infinite feed, images.
- [News APIs for TooBrief — can you use them?](./news_api_go-no-go.md) — `news_api_go-no-go`  
  Which news APIs are safe for a public consumer app.
- [TooBrief news pipeline vs Inshorts + adding News18](./news18_ingest_path.md) — `news18_ingest_path`  
  Existing aggregator path; add News18 via RSS + GNews fallback.
- [Web Admin Dashboard Plan](./web_admin_dashboard.md) — `web_admin_dashboard`  
  Browser admin UI + JWT over Postgres ops data.
- [Powerful TooBrief Admin Dashboard](./powerful_admin_dashboard.md) — `powerful_admin_dashboard`  
  Live health/providers, light/dark, usable ops screens → admin.toobrief.com.
- [Auto-publish + reject-only + live dashboard](./auto-publish_reject-only.md) — `auto-publish_reject-only`  
  Automatic publish; Reject for take-downs; live admin refresh.
- [Realtime Ops + Growth Cockpit (MVP)](./realtime_ops_cockpit.md) — `realtime_ops_cockpit`  
  Live ops from devices/events/ingest/push with one-click fix actions.

### Push notifications (recent)

- [BigPicture-style news notifications (FCM)](./bigpicture_fcm_notifications.md) — `bigpicture_fcm_notifications`  
  Data-only FCM + BigPicture tray alerts + tap opens article.
- [TOI-style BigPicture push notifications](./toi-style_fcm_notifications.md) — `toi-style_fcm_notifications`  
  Earlier TOI-style push plan (see BigPicture plan for shipped approach).
- [Allow-notifications prompt on install](./notification_allow_prompt.md) — `notification_allow_prompt`  
  Android 13+ system “Allow notifications?” on first open; ship via Play Store AAB.

---

## Archive

Older Cursor draft versions (same topic, multiple hashes) live in [`archive-all-versions/`](./archive-all-versions/). Prefer the canonical files above unless you need history.

_Synced from Cursor plans for TooBrief / Newscontent interns._
