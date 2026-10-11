# TooBrief English app experience fixes

## What changed

- Google login: Gradle reads the Web OAuth client for the app's Android package from `google-services.json`. Application startup injects it into the shared login code through a static reference, so resource shrinking/reflection cannot remove it. Duplicate sign-in taps are disabled, and ordinary users see readable errors instead of Firebase setup instructions.
- The app remains on `trusted-news-9b289`. The backend now verifies this project's tokens, including correct conversion of Google's X.509 certificates to RSA public keys. Push credentials remain separate.
- Google provider availability was checked successfully through Firebase's public authentication endpoint (HTTP 200 with a Google authorization URI). The debug SHA-1 matches the Android OAuth client in the configuration. The Web client ID was found in both debug and minified release APKs.
- Feed sessions start once. Returning to the app or marking a card read does not automatically refresh or reorder it. Existing card IDs keep their order; background arrivals append to the session. Explicit refresh or a category/language change starts a fresh order.
- Backend Redis prewarm now matches mobile media types, 20-item pages, full Technology categories, worldwide topic queries, and the Mind Fuel variant; the rollout prewarms English.
- Cached category cards appear immediately. Sibling categories warm in bounded parallel groups, without waiting for video requests. Cached hubs avoid repeated requests, and empty fetches do not permanently mark a hub warm.
- Android pagination cursors are scoped to category, media type, language, region, city, and state. Background prefetch cannot replace the visible hub's cursor. A mutex for each hub prevents a late warm request from resetting an active pagination request.
- Foreground requests keep sibling category caches, fetch the feed without waiting for preference synchronization, and do not wait for postcard requests or extra inventory pages to finish before showing cards. The background sync worker merges data instead of deleting category inventory.
- Global topic categories can include worldwide stories in the selected language. Local news and jobs retain the user's region. English remains English.
- Soft coral and apricot colors now cover primary controls, selected tabs, backgrounds, learning rewards, and dark mode. News cards have a warm paper canvas, rounded 24dp corners, and postcard spacing. Full titles and summaries from the earlier summarization fix remain intact.
- Videos retain hosted-only clips through API, cache, and display filters. YouTube uses its embedded player; mute/unmute is connected to its JavaScript API, and embed errors offer a link to watch on YouTube. WebViews are released when their cards leave the UI.
- Mind Fuel requests use a dedicated backend ranking/filter variant. Both client and server enforce the same knowledge/civic topic scope and exclude videos and entertainment filler. General-news topics require a learning signal; education and government schemes/policies are primary topics. The existing 10-brief ritual and account gate remain wired.
- Empty categories offer latest headlines and a retry instead of a repeated spinner or dead-end “No stories” message. This does not label unrelated stories as belonging to the requested category.

## Backend and inventory

107 ingestion feeds are configured, including Technology, Jobs, Health, and Science. The audit found large general-news backlogs starving smaller categories. The summarization queue now uses a SQL window partitioned by category, giving each category a turn before selecting its next story. This backfill rollout is scoped to English.

A live Technology example showed that healthy model requests can still produce copied titles or unsupported summary details. All such cards stay pending. A separate Blink70 headline step now handles an otherwise valid summary that copies its source title: it generates a fresh complete headline from the validated summary, then checks the entire card against the original article again. Invalid summaries never enter this step. Title repair is bounded to one request per final candidate batch. No quality gate or RSS-copy fallback was relaxed.

Continuous pagination covers available validated inventory (48-hour home window and seven-day category window). Some categories have little or no shippable inventory while their sources are extracted and summarized. Literal unlimited current news is not guaranteed; unread, cached, and paginated stories remain available without fabricating news.

## Verification

- 128 Android host tests passed, including stable reading order, language/session resets, Mind Fuel scope, hosted-only videos, and light/dark text contrast.
- Debug APK and minified release APK builds passed. Google Web client ID remains in each APK's DEX.
- 49 targeted backend tests passed: certificate/token verification, wrong-project and expired-token rejection, queue fairness, strict Mind Fuel, hosted-video eligibility, full-article coverage, copied headline/paragraph rejection, publication ordering, and title repair.
- The exact deployment image passed four token-verification checks before rollout.
- Live Blink70 title-stage test passed with synthetic factual news: a new complete title was generated, the summary was unchanged, and full card validation passed.
- API and worker changes were layered on the deployed English image, retaining its existing model dependencies; multilingual dependencies were not activated by this rollout.

## Live cache check

After matching prewarm to the mobile query, 28 English feed slices warmed without errors. From this server, Home returned 20 cards in 57ms, Mind Fuel returned 20 in 5ms, Videos returned 5 in 5ms, and the public HTTPS API returned 20 cards in 13ms. These measure warmed server requests, not end-to-end phone rendering or mobile-network latency.

## Artifacts and remaining release checks

`artifacts/TooBrief-English-Experience-debug.apk` is the signed test build. `artifacts/TooBrief-English-Experience-release-unsigned.apk` is the minified production build, but no release signing configuration exists in this workspace. `artifacts/SHA256SUMS.txt` records checksums.

No Android device was connected, so actual Google account selection, authenticated reading, video playback, and visual layout still need a phone check. Confirm the Play App Signing SHA-1 in Firebase before publishing. Nothing has been uploaded to Google Play. iOS source parity was updated, but an iOS build requires a Mac and was not run here.

Reference documentation: [Firebase Google login](https://firebase.google.com/docs/auth/android/google-signin), [Firebase provider preflight](https://docs.cloud.google.com/identity-platform/docs/reference/rest/v1/accounts/createAuthUri), [YouTube IFrame Player API](https://developers.google.com/youtube/iframe_api_reference).
