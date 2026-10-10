# Android 1.6.14 (versionCode 24): unread news on return

The preceding client explicitly ignored its new-visit policy in `onAppForeground`, restoring the same reading card on every warm reopen. Ordinary returns now reset the visit order, exclude the prior visit's displayed/swiped cards, start at the unread cached head and request fresh inventory without a refresh spinner. The reader's current visit stays stable during ordinary background feed updates.

Android screen locking and sharing preserve the current reading position on their next return. Deferred notification/deep-link returns also preserve the intended article. Cold starts and duplicate lifecycle starts do not cause an extra foreground refresh. Displayed cards are recorded immediately in durable local read history, without creating extra analytics view events; prefetches are not marked read. Dwell and swipe analytics retain their previous behavior.

This is a client update: backend deployment alone cannot change an already installed Play build. Build/sign using the existing Play upload key, then test Home/reopen, rapid close, screen lock/unlock, sharing, notification opening, offline returns and exhaustion of unread inventory on physical Android phones before rollout.

Live inventory recorded on 10 October 2026 (IST): 25 approved English stories in the last 24 hours and 33 in 48 hours. The separate 500/day goal remains unverified. An unread-only feed cannot promise a fresh story after its eligible inventory has been exhausted; it should show the caught-up state rather than repeat stories.

Verification: **150 Android host tests**, debug compilation, **10 backend unread-feed tests**, and optimized release compilation/lint/R8/packaging passed. The first release packaging daemon exited during R8; a bounded-memory retry with a 2 GiB heap, one worker and in-process Kotlin compilation succeeded. The idle compiler daemon created by this build was stopped after tests/compilation to free server memory. No deployed news services were stopped for packaging.

[Version 1.6.14 unsigned AAB](androidApp/build/outputs/bundle/archive/1.6.14/androidApp-release.aab): 11,302,900 bytes; SHA-256 `48f866f905076550711c313217686ec1705390c2380a700586211becdae47c49`. [Artifact verification](androidApp/build/outputs/bundle/archive/1.6.14/verification-1.6.14.json). This bundle is unsigned and has not been uploaded to Play; use the existing upload key. Physical-phone validation remains outstanding.
