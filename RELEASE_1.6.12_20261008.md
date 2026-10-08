# TooBrief 1.6.12 / version code 22 — update handoff

This candidate updates the existing Play app. It preserves Firebase project `trusted-news-9b289` and the installed app's data model. Backend and website changes are already deployed; no Play upload has been performed.

## Changes

- Fresh unread English feeds preserve backend India/local ranking and stable pagination. Opening a new visit excludes actually viewed stories and ordinary event duplicates; background refresh preserves the current card.
- Vertical swiping uses less drag-time visual work and a 20% commitment threshold. Room exposes eligible 48-hour inventory beyond the former 2,000-card display ceiling while protecting the current card, saved stories and reading history.
- Source-reviewed material developments can show `Updated` without exposing ordinary rewrites again. Held stories are removed or shown with a source-linked review notice rather than stale claims.
- The existing clean single-player YouTube design and coral/warm-paper theme remain. Verified Shorts inventory requires the configured backend YouTube credential and device testing.

## Build evidence

148 Android host tests passed, with no failures. Release assembly, release AAB, vital lint and Crashlytics mapping upload passed. The internal-beta APK's v2/v3 signature and 16KB alignment were verified. Final build log: `/tmp/toobrief-remaining-android-release.log`.

Artifacts and checksums: [runway artifacts](artifacts/runway-20261008/).

- [Internal beta APK](artifacts/runway-20261008/TooBrief-1.6.12-internal-beta.apk): latest optimized code, signed with the existing internal **debug certificate**. It cannot update a Play installation signed differently. Do not uninstall a reader's production app to bypass this mismatch and lose data.
- [Release AAB](artifacts/runway-20261008/TooBrief-1.6.12-release-unsigned.aab): **unsigned**, not ready for Play upload until signed/rebuilt with the owner's existing Play upload key.
- [Release APK](artifacts/runway-20261008/TooBrief-1.6.12-release-unsigned.apk): unsigned build output.
- [Checksums](artifacts/runway-20261008/SHA256SUMS.txt), [mapping](artifacts/runway-20261008/mapping.txt).

The normal debug APK retained in this directory predates the final `Updated` footer change; use the latest internal-beta artifact for that check.

## Owner release checks

1. Build/sign the AAB with the **existing upload key**. Check that code 22 is higher than the current Play release. No upload key is configured in this workspace; do not generate a replacement identity.
2. Register actual Play App Signing fingerprints in preserved Firebase `trusted-news-9b289`, then install through Play internal testing. Verify Google login, cancellation, switching identities, logout, deletion and recent-login recovery.
3. Test low-memory and midrange phones: repeated vertical swipes, deliberate horizontal category changes, rapid reversals, Details/Share/source return, offline recovery and background/resume. Confirm no unexpected queue advance, retained reading position, unread reopen behavior, and no duplicate loop when caught up.
4. Measure cached category paint <=300ms and first useful content <=2s on the agreed 4G setup; inspect frame drops and ANRs. Local backend load tests do not measure device smoothness.
5. After the backend credential and verified Shorts inventory are available, test sound choice, visible-player-only autoplay, native controls/captions, swipe settling, blocked/failed playback, Details pauses, backgrounding and absence of overlapping audio. Measure warm swipe-to-playing separately from initial startup.
6. Confirm a real release Crashlytics report, source-image cards, saves, search and sharing. Complete qualified editorial review, next budgeted GPU-output observation, backup approval and seven-day monitoring gates in the backend readiness record.
7. Release only after internal phone beta; staged Play rollout at 5%, 20%, then 100%, with at least 24 hours of monitoring between stages and rollback for critical defects.

No attached physical Android device was available during these checks. Passing compilation and host tests does not certify production-device playback, signing, login or performance.
