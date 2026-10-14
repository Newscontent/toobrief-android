# Postcard UI update — 14 October 2026

## Changes

- Main news cards show the complete cleaned headline and available summary. Removed the three-line headline limit, calculated summary line cap, and the additional summary word cap for valid briefs. Opening details or double-tapping is no longer required to finish reading the brief.
- Adaptive image height reserves room for the measured complete story at the current font scale. The original image aspect treatment is preserved, including publisher text inside images.
- Cards that cannot fit on a small display or with large accessibility fonts scroll within the same card. Text stays readable rather than being shrunk or clipped. This does not add missing text to summaries already truncated by a source/backend.
- Compact bottom navigation uses a 54dp minimum height plus the required system navigation inset, retaining Feed, Discover, Saved and Profile labels and tab semantics.
- Tighter source row, compact related-story previews, improved paragraph contrast, consistent spacing and simplified category/time footer give the story more room. Listen, save and share keep 48dp targets and existing callbacks.
- The current teal theme and existing feed loading, session, notification, save, follow, share and detail routes are preserved.

## Verification

- Shared Android host tests: 154 passed, zero failures/errors/skips.
- Android app unit tests: 4 passed, zero failures/errors/skips, including the notification bitmap sampling regression.
- New layout checks cover ordinary phone dimensions, a longer brief taking space from the image, and large-font overflow retaining a photo and same-card scrolling.
- Summary regression checks preserve the final sentence without appending old metadata or introducing a second word cap.
- An existing synthetic extractive-summary fixture was extended past the current 42-word minimum; production publication thresholds were not changed.
- Debug APK assembled successfully (`BUILD SUCCESSFUL`, 3m 48s): `androidApp/build/outputs/apk/debug/androidApp-debug.apk`, version 1.6.20 (30). Build log: `/tmp/toobrief-postcard-redesign-20261014.log`.
- `git diff --check` passed.

## Release limitations

No connected Android phone or emulator is available here. Visual alignment, TalkBack traversal and the interaction between an overflowing card and the vertical pager still require a physical-phone check, including a small screen, large fonts, save/share/listen and repeated swipes. No performance benchmark or claim of phone verification is made.

This change belongs to the pending 1.6.20 (30) update and includes the notification-image decoding fix. It has not been signed with the Play app key or uploaded to Play. Existing Play installations will retain their current UI until that update is released. The system navigation bar is controlled by Android and its safe inset remains intact.
