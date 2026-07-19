---
name: World-Class News App
overview: A phased plan to fix media/feed reliability (images, video, auto-publish, instant loading), redesign the app inspired by your mockups, optimize for mobile/tablet, and build a global+India growth strategy toward $1M/year without subscriptions.
todos:
  - id: media-fallbacks
    content: Implement 3-layer image fallback (ingest backfill, server proxy defaults, client category art) and remove loading spinner with prefetch + crossfade
    status: completed
  - id: video-fix
    content: Wire ArticleHeroVideo for YouTube/embed URLs in feed; ensure ingest sets media_type and poster_url
    status: completed
  - id: auto-publish
    content: Relax quality_service auto-publish threshold, shrink sensitive categories, add stale pending auto-approve job
    status: completed
  - id: refresh-merge
    content: Fix duplicate refresh, enable refreshIfStale(5min), merge feed on refresh instead of wipe
    status: completed
  - id: onboarding-ui
    content: Build splash, landing, language, topic picker onboarding flow with DataStore flag
    status: completed
  - id: discover-redesign
    content: Redesign SearchScreen into dashboard (Top Stories, Topics grid, Insights, Polls placeholder)
    status: completed
  - id: theme-polish
    content: Update theme to red accent, light/dark feed support, tablet hero aspect ratios
    status: completed
  - id: region-feeds
    content: Wire region param to Ktor feed/sync; add India vs International sections
    status: completed
  - id: supporting-screens
    content: Polish Search, Bookmarks (thumbnails), Profile split, Notification settings screen
    status: completed
  - id: monetization-prep
    content: Add analytics events for ad slots; plan AdMob native ads at month 3 milestone
    status: completed
isProject: false
---

# World-Class News App — Product & Engineering Plan

## Current state (what you already have)

Your app is a **Kotlin Multiplatform Compose** news client with a working **Inshorts-style vertical feed**, Room cache, Python backend, and admin dashboard. Key files:

| Area | Status today |
|------|----------------|
| Feed swipe | [`FeedScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt) — `VerticalPager`, topic strip |
| Images | [`ArticleHeroMedia.android.kt`](shared/src/androidMain/kotlin/com/prod/contentnews/feature/feed/ArticleHeroMedia.android.kt) — Coil + category placeholder; **spinner shown while loading** |
| Video | Code exists but **YouTube URLs fail** in `FeedVideoPlayer`; richer `ArticleHeroVideo` is **not wired** |
| Refresh | [`FeedViewModel.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedViewModel.kt) refreshes on open; **`refreshIfStale` unused** (`STALE_FEED_MILLIS = 0`) |
| Approval | Backend [`quality_service.py`](backend/api/quality_service.py) — auto-publish only if score ≥ 0.85; sensitive categories → `pending_review` |
| UI gaps | No onboarding; Discover/Search/Saved/Profile exist but are basic; [`ArticleScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/article/ArticleScreen.kt) is **unwired** |

```mermaid
flowchart LR
    subgraph today [Today]
        API[Backend API] --> Room[Room cache]
        Room --> Feed[Vertical feed]
        Admin[Admin dashboard] -->|manual approve| API
    end
    subgraph target [Target]
        API2[Auto-publish pipeline] --> Prefetch[Image prefetch]
        Prefetch --> Feed2[Instant swipe feed]
        Onboard[Onboarding] --> Feed2
        Discover[Discover dashboard] --> Feed2
    end
```

---

## Phase 1 — Media, feed freshness, and “no loading” images (2–3 weeks)

**Goal:** Every card shows something instantly; video works; refresh always surfaces new stories; no manual approval bottleneck.

### 1A. Missing images — 3-layer fallback (never blank)

| Layer | Where | Action |
|-------|-------|--------|
| **Ingest** | [`ingest.py`](backend/api/ingest.py) `resolve_article_image_url` | Already OG-scrapes; **run `backfill_missing_images` on every ingest cycle** (currently only at end of ingest) |
| **Proxy** | [`main.py`](backend/api/main.py) `/v1/articles/{id}/image` | Add fallback: publisher favicon → category default art URL (static CDN assets per `NewsCategory`) |
| **Client** | [`ArticleHeroMedia.android.kt`](shared/src/androidMain/kotlin/com/prod/contentnews/feature/feed/ArticleHeroMedia.android.kt) | Replace plain color placeholder with **designed category cards** (icon + gradient, like your mockup topic tiles); show **blurred thumbnail** while full image loads |

**Remove visible loading:** Replace `CircularProgressIndicator` in `SubcomposeAsyncImage.loading` with:
- Show **cached thumbnail / category art immediately**
- Crossfade to full image (Coil `crossfade`)
- Prefetch **next 2 cards** in `VerticalPager` via `LaunchedEffect(pageIndex)` + Coil `enqueue`

### 1B. Video on feed cards

Root cause: [`FeedVideoPlayer.kt`](shared/src/androidMain/kotlin/com/prod/contentnews/feature/feed/FeedVideoPlayer.kt) uses raw ExoPlayer; YouTube/embed URLs do not play.

| Fix | File |
|-----|------|
| Route YouTube/embed → `ArticleHeroVideo` (WebView + ExoPlayer) | [`ArticleHeroMedia.android.kt`](shared/src/androidMain/kotlin/com/prod/contentnews/feature/feed/ArticleHeroMedia.android.kt) |
| Use `isDirectPlayableVideo()` / `isYouTubeVideo()` from [`ArticleVideo.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/util/ArticleVideo.kt) | Same |
| Ensure ingest sets `media_type=video` + `poster_url` | [`ingest.py`](backend/api/ingest.py) |
| Optional: `contentType=video` filter for a “Videos” topic | [`KtorNewsRemoteDataSource.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/core/network/KtorNewsRemoteDataSource.kt) |

### 1C. Auto-approve (no dashboard dependency)

Today in [`quality_service.py`](backend/api/quality_service.py):
- Missing image only costs **0.1** score (does not block alone)
- **Sensitive categories** (Healthcare, Finance, GovernmentPolicies, etc.) force `pending_review`

**Recommended policy (safe auto-publish):**

```python
# quality_service.py — proposed changes
AUTO_PUBLISH_THRESHOLD = 0.75  # was 0.85
SENSITIVE_CATEGORIES = {"Crime", "War", "Religion"}  # shrink list
# Add nightly job: auto-approve pending_review older than 2h if score >= 0.70
```

- Keep admin dashboard for **boost/reject** only, not daily operations
- Add env flag `AUTO_PUBLISH_MODE=aggressive|balanced|strict` for production control

### 1D. Refresh = new news every time

| Issue | Fix |
|-------|-----|
| Double refresh on feed open | Remove duplicate `LaunchedEffect` refresh in [`FeedScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt) OR `init` in ViewModel — keep one |
| `STALE_FEED_MILLIS = 0` | Set to **5 minutes**; call `refreshIfStale()` from [`ContentApp.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/ContentApp.kt) on app resume |
| Refresh wipes unsaved feed to page 1 only | In [`RoomArticleRepository.kt`](shared/src/androidMain/kotlin/com/prod/contentnews/core/database/RoomArticleRepository.kt): **merge by `feedRank`**, dedupe by `id`, keep cursor for load-more |
| Same stories on swipe | Backend: ensure `/v1/feed` sorts by `published_at` + `rank_score`; client: scroll-to-top + toast “X new stories” (already partially in `FeedViewModel`) |

### 1E. Image performance checklist

- Coil: request **device-width-sized** images (not `Size.ORIGINAL` for display) in [`HeroImageRequest.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/util/HeroImageRequest.kt)
- Backend image proxy: add `?w=720` resize param (or generate WebP thumbnails at ingest)
- `beyondViewportPageCount = 2` on `VerticalPager` for smoother swipe
- Disk cache already 256MB in [`ContentNewsApplication.kt`](androidApp/src/main/kotlin/com/prod/contentnews/ContentNewsApplication.kt) — good

---

## Phase 2 — UI redesign (inspired by mockups, your own brand) (3–4 weeks)

**Design direction:** Clean white/dark surfaces, **red accent** (like mockups), rounded cards, generous spacing — not a clone of Inshorts.

### 2A. New screens & navigation

Introduce **Navigation Compose** `NavHost` in [`ContentApp.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/ContentApp.kt):

```mermaid
flowchart TB
    Splash[Splash] --> Onboard{First launch?}
    Onboard -->|yes| Landing[Landing + Get Started]
    Landing --> Lang[Language picker]
    Lang --> Topics[Topic grid 3-5 picks]
    Topics --> SignIn[Sign in optional]
    SignIn --> Main[Main tabs]
    Onboard -->|no| Main
    Main --> FeedTab[Feed swipe]
    Main --> DiscoverTab[Discover dashboard]
    Main --> SavedTab[Bookmarks]
    Main --> ProfileTab[Profile]
    DiscoverTab --> FeedTab
    ProfileTab --> NotifSettings[Notification prefs]
```

| Screen | Inspired by mockup | Implementation |
|--------|-------------------|----------------|
| **Splash + Landing** | Screen 1–2 | New `feature/onboarding/` composables; persist `hasCompletedOnboarding` in DataStore |
| **Language** | Screen 4 | Wire existing `AppLanguage` enum in [`NewsModels.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/core/model/NewsModels.kt) to [`AppStrings.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/core/localization/AppStrings.kt) (start with **English + Hindi**) |
| **Topic picker** | Screen 5–6 | Reuse category grid from Settings; save to `favoriteTopics` |
| **Discover dashboard** | Home mockup | Evolve [`SearchScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/search/SearchScreen.kt): My Feed / Top Stories / Trending chips, Notifications strip, Insights carousel, Topics grid, Polls card |
| **Feed** | Feed mockup | Polish [`InshortsArticleCard`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt): source pill, speaker icon (TTS later), “swipe for more” hint, floating action row (share/bookmark/open) |
| **Search** | Search mockup | Recent searches in Room; empty state illustration |
| **Bookmarks** | Bookmark mockup | Thumbnail + headline list (not text-only) |
| **Profile** | Profile mockup | Split account card from [`SettingsScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/settings/SettingsScreen.kt); Language / Notification / Mode toggle |
| **Notification settings** | Notification mockup | New screen: master toggle, pause, category grid (reuse topic picker UI) |

### 2B. Theme updates

| Token | Current | Proposed |
|-------|---------|----------|
| Accent | Blue `FeedAccent` | Brand red `#E53935` (mockup) with pink chip backgrounds |
| Feed canvas | Always black | **Respect light/dark theme** (mockup shows both modes) |
| Cards | White on black | Surface cards with 16dp radius, subtle elevation in light mode |

Files: [`Color.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/ui/theme/Color.kt), [`Theme.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/ui/theme/Theme.kt)

### 2C. Tablet layout

Already has `NavigationRail` at 720dp in [`ContentApp.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/ContentApp.kt):
- Feed: max card width ~480dp centered, taller hero ratio on tablets
- Discover: 2-column grid for Topics
- Use `BoxWithConstraints` for hero aspect ratio: **16:10 phone, 16:9 tablet**

---

## Phase 3 — Global + India product strategy (ongoing)

### 3A. Regional architecture

Backend already has `region` per article and `/v1/feed/local`. Wire from app:

| Region | Focus | Categories to prioritize |
|--------|-------|-------------------------|
| **India (`in`)** | Primary growth | Sports, Bollywood, GovernmentSchemes, Agriculture, MandiPrices, DistrictNews, LocalJobs, Weather — already in [`LaunchCatalog.localPriorityCategories`](shared/src/commonMain/kotlin/com/prod/contentnews/core/model/LaunchCatalog.kt) |
| **UK / EU (`uk`, `eu`)** | Trust + depth | WorldNews, Politics, Business, Science, Climate |
| **US (`us`)** | Scale | Tech, Finance, Startups, Sports |
| **Germany (`de`)** | Localization | German-language sources + `AppLanguage.German` |

**App changes:**
- Add **region selector** in onboarding + Profile (default from device locale)
- Pass `region` to sync/feed in [`KtorNewsRemoteDataSource.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/core/network/KtorNewsRemoteDataSource.kt) (today hardcoded `"global"`)
- “**India**” and “**International**” as top-level Discover sections (mockup)

### 3B. What to add (high retention)

| Feature | Why | Effort |
|---------|-----|--------|
| **Daily Briefing** push (8am local) | Habit loop | Medium — FCM + [`admin_routes.py`](backend/api/admin_routes.py) notifications |
| **Polls** (1 per day) | Engagement (mockup) | Medium — new `polls` table + UI card |
| **Read aloud (TTS)** | Accessibility + commute use | Low — Android `TextToSpeech` on headline |
| **Breaking news chip** | Urgency | Low — `is_breaking` flag on articles |
| **In-app article reader** | Time-on-app vs browser bounce | Medium — wire [`ArticleScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/article/ArticleScreen.kt) |
| **Native share sheet** | Viral growth | Low — Android `ACTION_SEND` |
| **Streak / “caught up”** | Gamification | Low |

### 3C. What to remove or defer (focus)

- **Manual approval queue** as daily workflow → auto-publish (Phase 1)
- **40+ categories in feed strip** → show **user’s 5–8 picks** + “More”
- **Competing with LinkedIn** directly → position as **“60-second news”** not professional network; add **Jobs/Layoffs** category instead
- **iOS parity** → defer until Android PMF; stub [`ArticleHeroMedia.ios.kt`](shared/src/iosMain/kotlin/com/prod/contentnews/feature/feed/ArticleHeroMedia.ios.kt) blocks iOS launch

### 3D. Content moat (how to beat other news apps)

1. **Speed:** Auto-ingest every 15–30 min per source; rank by freshness + dwell (already in `analytics_service.py`)
2. **Personalization:** Onboarding topics → feed rank boost (wire `favoriteTopics` to backend `/v1/sync`)
3. **Local depth (India):** District news, mandi prices, govt schemes — competitors lack this
4. **Trust panel:** You already have `TrustSignal` — surface “Source · License · Region” on every card
5. **No paywall:** Free full feed = growth advantage over NYT/WSJ

---

## Phase 4 — Growth & $1M/year without subscription (CEO lens)

### 4A. Realistic revenue math

Target: **$1M/year ≈ $83K/month**

| Channel | Assumption | Monthly revenue |
|---------|------------|-----------------|
| **Display ads** (AdMob) | 500K DAU × 5 impressions × $1.5 CPM | ~$3,750 |
| **Native in-feed ads** | 500K DAU × 2 × $8 CPM | ~$24,000 |
| **Affiliate** (jobs, finance, travel) | 50K clicks × $0.50 CPC | ~$25,000 |
| **Sponsored stories** | 10 brands × $5K/month | ~$50,000 |

**You need ~500K–1M DAU** for $1M on ads/affiliate alone. Subscription-free is viable but requires **scale + engagement**, not just features.

### 4B. Growth funnel (first 6 months)

```mermaid
flowchart LR
    Acquire[ASO + Shorts + Referrals] --> Onboard[Onboarding topics]
    Onboard --> Habit[Daily push briefing]
    Habit --> Retain[Polls + bookmarks + streak]
    Retain --> Monetize[Native ads + affiliate]
```

| Month | Focus | KPI |
|-------|-------|-----|
| 1–2 | Phase 1 fixes + India launch | D1 retention > 35% |
| 3–4 | Onboarding + Discover redesign | 10K installs/week |
| 5–6 | Push + polls + Hindi | 50K DAU |
| 7–12 | UK/US sources + ads | 200K+ DAU |

### 4C. Monetization implementation (no subscription)

1. **Month 3:** AdMob banner on Discover only (non-intrusive)
2. **Month 5:** Native ad slot every 8th feed card
3. **Month 6:** Affiliate modules — “Jobs near you”, “Gold/FX rates” for India
4. **Month 8:** Sponsored “Insights” cards on Discover
5. **Track everything** via existing [`NewsAnalytics.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/core/network/NewsAnalytics.kt) + backend dashboard

**Do not add subscription in year 1** — growth and ad inventory matter more early on.

### 4D. India vs global balance

| India (60% effort) | Global (40% effort) |
|--------------------|---------------------|
| Hindi UI + voice | English-first UK/US feeds |
| Local categories (mandi, schemes, district) | WorldNews, Tech, Business |
| WhatsApp share optimization | ASO for US/UK Play Store |
| Cricket/sports push alerts | Timezone-aware briefing push |
| UPI-friendly affiliate (Flipkart, jobs) | Amazon affiliate US/UK |

---

## Recommended execution order

| Priority | Work | Impact |
|----------|------|--------|
| **P0** | Image instant load (no spinner, prefetch, placeholders) | User sees “broken” app without this |
| **P0** | Auto-publish policy + backfill images | Stories actually appear |
| **P0** | Video routing fix (YouTube) | Video cards work |
| **P1** | Refresh merge + stale refresh | “New news on open” |
| **P1** | Onboarding + topic picker | Retention + personalization |
| **P2** | Discover dashboard redesign | Mockup home experience |
| **P2** | Region wiring (India + global) | Global ambition |
| **P3** | Profile / notification settings UI | Mockup completeness |
| **P3** | AdMob integration | Revenue path |

---

## Success metrics to track

- **Feed:** % articles with hero image, image load time p95, video play success rate
- **Freshness:** % new articles on refresh, time from publish → in-app
- **Engagement:** D1/D7 retention, stories/session, bookmark rate
- **Growth:** Installs by country, organic vs paid
- **Revenue:** ARPDAU, eCPM, affiliate CTR (once ads live)

---

## Risks & mitigations

| Risk | Mitigation |
|------|------------|
| Auto-publish spreads low-quality news | Keep clickbait penalty; admin reject + source block |
| Copyright on images | Keep metadata-only license path; proxy + attribution |
| $1M unrealistic at low DAU | Set milestone: $10K/month at 50K DAU first |
| Scope creep (LinkedIn competitor) | Stay “short news + local India depth” positioning |
