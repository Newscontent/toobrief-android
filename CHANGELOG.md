# Changelog

All notable TooBrief Android (`toobrief-android`) releases.  
Play Store upload is **manual**. GitHub Releases on `v*` tags build a signed AAB artifact when CI secrets are present.

Format based on [Keep a Changelog](https://keepachangelog.com/). Version bumps live in `androidApp/build.gradle.kts`.

## [Unreleased] — 2026-10-11 ClearTake UI + Bedrock cards

### Added
- First-six language picker (en, hi, ta, te, mr, bn); English-only launch gate removed
- Treat `bedrock` (Nova Lite) summaries as ClearTake on the client
- Discover Spotlight / list use `FallbackHeroImage` (URL retries + publisher/category placeholder — no blank red-line heroes)

### Changed
- Feed postcard: larger standard **3:2** hero on every card
- Larger headline (~23sp) and body (~17sp) type to fill blank space under the hero
- Reserve related-briefs slot height; strip appears when related stories load (layout auto-adjusts)
- Server briefs moving to **50–58 words** (client still accepts ≥42 so older cards remain visible)

### Notes
- Rebuild/install APK from `d7a54f4`+ to see layout changes on device
- Backend Bedrock path already shipping rewritten title + brief

## [1.6.3] — 2026-09-14

**versionCode:** 13

### Added
- Spark UI redesign (Ocean Ink tokens, Spark motion) across feed, discover, and profile
- Durable “watched” stories so refresh/rebuild pages into fresh unread news (non-repeating feed)
- Persist following labels on profile/follow polish
- Seven-language launch set with scrollable language picker and instant hubs
- Indic language hubs that fill and warm like English

### Changed
- Faster hot-hub switches; feed served from API only
- Feed cards always refresh on open; card layout polish
- Feed heroes fill edge-to-edge (no letterbox bars)

### Fixed
- Unit tests broken by exam-signal bleed and hub strip size

## [1.6.2] — 2026-09-12

**versionCode:** 12

### Changed
- Play Store version bump only (bundle for store upload)

## [1.6.1] — 2026-09-11

**versionCode:** 11

### Changed
- Startup loader aligned with TooBrief TOB mark
- Wire Mind Fuel entry from Profile / Settings

### Fixed
- Nested KDoc that broke the Android compile

## [1.6.0] — 2026-09-10

**versionCode:** 10

### Changed
- EyeNewz → TooBrief rebrand (UI, docs, stale repo URLs)
- Full ~65-word briefs on feed cards (was ~34-word truncate)
- Prefer CloudFront hero URLs so images load without the API proxy
- TooBrief UI polish for Play release

### Fixed
- Hotlink / CDN hero loading (Referer, coverage parity Android + iOS)
- Android and iOS compile blockers (Clock/Instant, shared code, CI gate)

## [1.5.0] — 2026-08-28

**versionCode:** 9

### Fixed
- NDTV and other hotlink-protected publisher images in the mobile app

## Earlier releases (summary)

| Version | Code | Highlight |
|---------|------|-----------|
| [1.4.1] | 8 | Feedback + rate-app, endless feed, profile redesign, India Trending |
| [1.4.0] | 7 | Play Store bump |
| [1.3.0] | 6 | For You Phase 1, Lumen Profile |
| [1.2.0] | 5 | Unseen refresh, TTS, flexible Play updates |
| [1.1.2] | 4 | Version-tag AAB CI fix |
| [1.1.1] | 3 | BigPicture FCM, notification permission prompt *(GitHub Release exists)* |
| [1.1.0] | 2 | UI polish, feed media language filtering |
| [1.0.0] | 1 | Initial release |

## Links

- App: [Play Store](https://play.google.com/store/apps/details?id=com.prod.contentnews)
- Repo: [Newscontent/toobrief-android](https://github.com/Newscontent/toobrief-android)
- Design: [docs/UI_DESIGN_SYSTEM.md](docs/UI_DESIGN_SYSTEM.md)

[1.6.3]: https://github.com/Newscontent/toobrief-android/releases/tag/v1.6.3
[1.6.2]: https://github.com/Newscontent/toobrief-android/releases/tag/v1.6.2
[1.6.1]: https://github.com/Newscontent/toobrief-android/releases/tag/v1.6.1
[1.6.0]: https://github.com/Newscontent/toobrief-android/releases/tag/v1.6.0
[1.5.0]: https://github.com/Newscontent/toobrief-android/releases/tag/v1.5.0
[1.4.1]: https://github.com/Newscontent/toobrief-android/commit/46afc60
[1.4.0]: https://github.com/Newscontent/toobrief-android/commit/0370593
[1.3.0]: https://github.com/Newscontent/toobrief-android/commit/1daa944
[1.2.0]: https://github.com/Newscontent/toobrief-android/commit/6934210
[1.1.2]: https://github.com/Newscontent/toobrief-android/commit/ac2d921
[1.1.1]: https://github.com/Newscontent/toobrief-android/releases/tag/v1.1.1
[1.1.0]: https://github.com/Newscontent/toobrief-android/commit/292ef02
[1.0.0]: https://github.com/Newscontent/toobrief-android/releases/tag/v1.0.0
