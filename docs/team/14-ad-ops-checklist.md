# Ad Ops checklist (native feed ads)

**Gate:** Native ads stay **off** until D7 retention ≥ **20%** (see `/api/v1/ads/status` and admin Analytics). Override only with `ADS_FORCE_ENABLE=1`.

Derived from publisher Ad Ops practices (GAM trafficking, QA, pacing, reconciliation) — adapted for TooBrief scale.

## Before enabling

- [ ] Confirm `ads.enabled` is true in admin `/api/v1/admin/ads/status` (D7 meets threshold or force flag documented)
- [ ] AdMob and/or Google Ad Manager account ready; Android app unit IDs created
- [ ] Native in-feed placement defined (every N cards; never on postcard slots)
- [ ] Creative / policy QA: no misleading “news card” ads; clear ad label
- [ ] Trafficking QA: targeting, ad tags, third-party trackers (VAST if video) tested on staging
- [ ] Client `recordAdImpression` / `recordAdClick` posting only when `adsEnabled()` is true
- [ ] Finance knows billing cycle and discrepancy process

## After launch (first 2 weeks)

- [ ] Monitor under-delivery / fill rate daily
- [ ] Tech + ops debug ad-serving issues (blank slots, wrong size)
- [ ] Reconcile delivered vs billed impressions weekly
- [ ] Watch D7 retention — if it drops >3 pts after ads, reduce frequency or pause
- [ ] Optional: MOAT / IAS / DV360 viewability later

## What TooBrief does earlier than brand ads

- Affiliates on AI / exam hubs (higher fit, lower UX risk)
- Coaching digests B2B (see GROWTH_AND_ROI.md)

## Code touchpoints

| Piece | Path |
|-------|------|
| Gate + checklist payload | `backend/api/ads_gate.py` |
| Public status | `GET /api/v1/ads/status` |
| Admin status | `GET /api/v1/admin/ads/status` |
| Client gate | `NewsAnalytics.adsEnabled()` |
| Impression hooks | `FeedViewModel.recordAdImpression`, Discover dashboard |
