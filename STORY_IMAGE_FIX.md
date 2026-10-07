# Source photos on news cards

Implemented on 5 October 2026. English remains the rollout focus.

## Causes

A nonempty publisher image URL previously passed the feed gate even when it returned 403, expired, or failed to decode. The image repair task checked that a hotlink downloaded but skipped mirroring it when its URL had not changed. The Android/iOS shared candidate list returned only CDN URLs whenever a CDN URL existed, preventing recovery through the article proxy or publisher photo. Some publishers use a placeholder `src` and put the actual photo in lazy-load attributes. Compressed image byte thresholds also rejected genuine photos, while an image header without successful decoding could pass verification.

## Fix

Image news cards require a non-generic hosted story photo. The API waits for mirroring before exposing publisher-only cards in feeds, search, article detail, related results, and cached-ID hydration. Feed cache keys include the new image policy. The image cache has a new namespace so legacy generated category artwork cannot reappear as a successful story image.

The image endpoint returns a retryable error if it cannot recover a story photo; it no longer caches category artwork as the article image. The app tries the CDN first, followed by the story proxy and original publisher image. It never borrows another story's photo.

Photo verification requires a successful image decode and adequate dimensions. Lazy `data-src`, `data-lazy-src`, `data-original`, and `data-srcset` are considered before placeholder attributes. Recovery processes English published and held stories, prioritizes missing mirrors, attempts stored image sources before scraping, and gives each attempted story a shared one-hour cooldown. Successful repairs commit individually and evict stale image bytes before warming the replacement.

## Verification

- All 130 Android host tests passed, including CDN fallback and exclusion of unrelated photos.
- Updated debug and minified release APKs built successfully.
- 72 backend tests passed across authentication, summarization, feed policies, DTOs, extraction of lazy photos, image decoding, cache invalidation, and photo recovery behavior.
- Final deployed English home audit paginated through 128 distinct cards: all 128 hosted photos returned successfully and decoded, with zero failures; all cards had Blink70 summaries.
- A separate repair pass checked 70 validated English stories lacking mirrors and successfully hosted 63 source photos. Seven remained held by the photo requirement. Other workers were also recovering images during the audit, so counts describe that pass rather than the entire inventory.

## Artifacts and limits

`artifacts/TooBrief-English-Images-debug.apk` includes the app fallback fix. `artifacts/TooBrief-English-Images-release-unsigned.apk` is the minified release build; its checksum is recorded alongside the debug build. This build still needs testing on a phone; no device is connected here. An image can still fail during a network or CDN outage. The feed requirement prevents publishing a card based solely on a broken hotlink; it cannot guarantee delivery while the device is offline. Publisher-blocked photos remain held rather than being replaced with unrelated photos.

The production APK still requires release signing and distribution. No Play Store upload was performed.
