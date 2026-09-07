---
name: Fix share media auth
overview: Fix share sheet, blank hero images, YouTube Error 153, Google Sign-In config path, and redesign the Open original CTA—plus a short list of follow-up polish suggestions.
todos:
  - id: share-sheet
    content: Add expect/actual shareText and wire feed + settings Share to ACTION_SEND chooser
    status: completed
  - id: blank-images
    content: Fix ArticleImageUrls MetadataOnly + prefer proxy for hero images
    status: completed
  - id: youtube-153
    content: Fix YouTube WebView embed with Referer / loadDataWithBaseURL
    status: completed
  - id: google-signin-ux
    content: Softer release UX when Google Sign-In not configured; document Firebase steps
    status: completed
  - id: open-original-cta
    content: Redesign TapToReadBar into polished Open original pill button
    status: completed
isProject: false
---

# Fix share, images, video, Google Sign-In, CTA

## Root causes (from screenshots + code)

| Issue | Cause |
|---|---|
| Share “not working” | Share calls `uriHandler.openUri(originalUrl)` — opens browser, not Android share sheet |
| Blank / placeholder images | `MetadataOnly` articles force empty image candidates → always `CategoryHeroPlaceholder` |
| YouTube Error 153 | WebView loads embed **without Referer** headers |
| Google error on Profile | Missing/blank `default_web_client_id` (no usable `google-services.json` / Web client ID in the built APK) |
| Weak “Open original” button | Flat full-width bar with no elevation/icon hierarchy |

## 1. Share button → system share sheet

**File:** [`FeedScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt) (~352)

Replace `uriHandler.openUri(...)` with a platform share API:

- Add `expect fun shareText(title: String, text: String)` in shared commonMain
- Android actual: `Intent.ACTION_SEND` + `Intent.createChooser` with headline + URL
- Keep `viewModel.recordShare(article.id)` for analytics
- Also fix Settings “Share app” the same way in [`SettingsScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/settings/SettingsScreen.kt)

## 2. Blank images

**File:** [`ArticleImageUrls.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/util/ArticleImageUrls.kt)

- Stop returning `emptyList()` for MetadataOnly when `imageUrl` / `posterUrl` / `thumbnailUrl` exist
- Prefer **API image proxy first**, then direct URLs (proxy already sends Referer; reduces hotlink blanks)
- Leave placeholder only when truly no usable URL

## 3. YouTube Error 153

**File:** [`ArticleHeroVideo.android.kt`](shared/src/androidMain/kotlin/com/prod/contentnews/feature/feed/ArticleHeroVideo.android.kt)

- Load embed with headers: `Referer: https://toobrief.com` and `Referrer-Policy: strict-origin-when-cross-origin`
- Prefer `loadDataWithBaseURL("https://toobrief.com/", iframeHtml, ...)` as primary path (most reliable for Error 153)
- On persistent failure: show poster + “Watch on YouTube” that opens the YouTube app/browser (already partially present)

## 4. Google Sign-In error

**Code cannot invent Firebase credentials.** Plan:

**You (Firebase Console — required once):**
1. Enable Authentication → Google for package `com.prod.contentnews`
2. Add **debug SHA-1** and **Play App Signing SHA-1**
3. Download `google-services.json` into [`androidApp/google-services.json`](androidApp/google-services.json) (must include Web client `client_type: 3`)

**Code polish (small):**
- Soften Profile UI when Sign-In is unconfigured: hide the red setup dump behind a short “Sign-in unavailable” + “Set up later” instead of the long developer message in release builds ([`GoogleSignInButton.android.kt`](shared/src/androidMain/kotlin/com/prod/contentnews/feature/settings/GoogleSignInButton.android.kt))

## 5. Redesign “Open original” CTA

**File:** [`FeedScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt) `TapToReadBar`

Replace flat bar with a pill CTA:
- Brand-red / accent filled button, 52dp height, 16–20dp corner radius
- Leading open-in-new / arrow icon + “Open original”
- Horizontal margins so it doesn’t look like a stuck footer strip
- Slight elevation / ink contrast for dark mode

## 6. Suggestions (do after the five fixes if time)

- Topic strip still clips hub names on swipe — finish `BringIntoView` centering / padding so “Tools & Apps” never shows as “ols & Apps”
- Share should include short headline + URL for better WhatsApp cards
- Video cards: show poster image under failed embeds instead of empty grey
- Profile: move Google Sign-In behind a “Coming soon” gate until Firebase SHA is confirmed on Play

## Out of scope

- Full Signal Deck visual redesign
- New Play Console listing assets
