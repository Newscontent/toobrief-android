# TooBrief 1.6.11 feed stability review

Scope: Android and English. Version code 21. This is an internal phone-beta candidate; physical swipe/ANR testing is still required.

## Changes

- Fresh app processes start with the newest unread cached stories. Returning to the feed after at least 30 seconds in the background starts another unread visit; quick interruptions preserve the current story. Background refresh appends stories without reordering the active queue. Already-read cards remain available for swipe-back during the visit.
- The Room feed window now selects the latest 2,000 cached articles and explicitly includes the currently protected story. Previously, oldest insertion ranks could hide newly cached stories after the display limit was reached. Saved rows and durable read history are retained; no database schema migration is required.
- Feed decoding/filtering and ordering run on `Dispatchers.Default`. Reading/streak-only preference updates no longer restart feed observation. Widget writes run on `Dispatchers.IO`; system bars update only when the theme changes.
- Headline/brief formatting and text measurement are remembered across card recompositions. The visible-card effect no longer restarts just because another page was fetched. Repeated visibility of the same story does not restart dwell tracking or duplicate its initial impression.
- Each repeated share postcard has a unique stable key anchored to its preceding story, preventing duplicate pager identities on long feeds.
- Category changes require a deliberate horizontal gesture. Diagonal gestures favor the vertical pager, and a gesture already consumed by another control is respected. Multi-touch cancels category switching. Videos retain their native player controls.
- If cached stories are already read, the app shows a caught-up state rather than recycling them as unseen stories. Network failures retain retry actions.

## Verification

- `python3 scripts/check-feed-cache-query.py` passes against the actual Room SQL: a new story appended after more than 2,000 cached rows is visible; an older protected story stays included without duplication; saved data remains intact.
- Regression tests cover fresh-visit read exclusion, live read updates without card movement, background/return policy, clock rollback, long-feed postcard keys and diagonal/category gesture intent.
- All 147 Android host tests passed across 31 suites: zero failures, errors or skips. Debug and optimized release builds, release vital lint and Crashlytics mapping upload passed. Final build log: `/tmp/toobrief-smooth-feed-validation-20261008.log`.
- Artifacts and checksums are in `artifacts/smooth-feed-20261008/`. `TooBrief-1.6.11-internal-beta.apk` uses optimized release code signed with the existing Android debug certificate; v2/v3 signature and 16KB alignment checks passed. It is for internal testing, not a Play-signed release. The original unsigned release and normal debug APK are retained separately. Firebase project is preserved; the internal certificate matches the bundled debug OAuth entry.

## Limits and phone beta

The backend snapshot during this review reported approximately seven-hour-old published inventory and 10,229 pending English briefs while Blink70 was outside its scheduled availability window. App freshness means new to the reader when eligible unread stories exist; no client change can manufacture new verified articles. The earlier summarization/inventory and YouTube credential release gates remain in `toobrief-backend/PRODUCTION_READINESS.md`.

Test the updated APK on the affected phone: 100 rapid/slow news swipes, long feeds with repeated postcards, category switches, rotation/large fonts, offline recovery, quick background/return, a return after 30 seconds, and relaunch after reading several cards. Verify saved stories, source opening, login and videos separately. Collect a real ANR/crash report if freezing remains; host unit tests do not measure phone frame timing.

The shared host ran short of RAM/swap during the initial build. That build was stopped through its existing terminal session. Verification uses one worker and bounded JVM memory, and does not change production service resource allocation.
