# Android 1.6.13 (versionCode 23)

Implemented for the next Play update: complete news notification titles, no repeated expanded titles, immediate text followed by persistent/retried hosted photos, bounded image decoding, no resurrection after dismissal, uniform card image slots, related-story strips on eligible settled cards with bounded caching/cancellation, and Retry for unavailable article requests.

Debug Kotlin compilation, 148 shared Android tests, release compilation/lint/packaging and Crashlytics mapping upload passed. The resulting [AAB](androidApp/build/outputs/bundle/archive/1.6.13/androidApp-release.aab) is **unsigned**. Latest backend release `backend-source-preparation:20261010` is deployed; the full backend report is at `../toobrief-backend/NEWS_DELIVERY_FIXES_20261009.md`. The later throughput/recovery fixes change backend/dashboard code only; this Android artifact remains unchanged.

Release signing configuration is absent on this host. Build/sign using the existing Play upload key on the signing machine. Verify image notifications in background/cold start, dismiss during download, interrupted networks, bookmark/open, normal and large-font swiping, related-story opening, and Play-signed Google login on real phones before rollout.

As of 10 October 2026 (IST), the user accepts 500 fresh, approved daily stories. This revised target is not yet verified; it is not a publication or reading cap. Continuous pagination uses available unread inventory, with no duplicate loops or stale-story recycling. Do not describe ingestion totals as published inventory.
