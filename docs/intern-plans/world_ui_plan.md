---
name: World UI Plan
overview: Create a staged UI/UX modernization plan for the Compose Multiplatform news app, using the provided screenshots as product references while preserving the app's existing architecture. The plan covers adaptive phone/tablet UI, feed polish, settings/profile/auth, localization for Indian languages, personalization, ads, rural/agriculture content, and launch sequencing.
todos:
  - id: adaptive-shell
    content: Design adaptive app shell with phone bottom navigation, tablet navigation rail, branded theme, icon system, and reusable layout constraints.
    status: completed
  - id: feed-polish
    content: Redesign feed card hierarchy with hero media, trust/source labels, headline/summary readability, save/share actions, and ad-slot placeholders.
    status: completed
  - id: discover-local
    content: Plan Discover page sections for search, trending, insights, topics, regional updates, agriculture, government schemes, finance, jobs, and notifications.
    status: completed
  - id: profile-settings
    content: Plan Profile, logged-out auth prompt, Saved upgrades, user-friendly settings, preferences, language picker, feedback, legal, and data controls.
    status: completed
  - id: localization-strategy
    content: Define shared string resources, language picker, localized categories, relative times, and India-first language rollout.
    status: completed
  - id: backend-growth
    content: Plan required backend/model work for auth sync, language/region metadata, ads consent, regional sources, agriculture/prices, and preference ranking.
    status: completed
isProject: false
---

# World-Class News App UI Plan

## Current Reality

The app already has a solid Compose Multiplatform base, but it is still a lean news reader rather than a full consumer-grade app. The main shell is in [`shared/src/commonMain/kotlin/com/prod/contentnews/ContentApp.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/ContentApp.kt): it uses four bottom tabs, manual tab state, emoji icons, and no adaptive tablet navigation.

```kotlin
private enum class TopLevelRoute(val label: String, val icon: String) {
    Feed("Feed", "📰"),
    Search("Search", "🔍"),
    Saved("Saved", "★"),
    Settings("Controls", "⚙"),
}
```

The feed in [`shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt) already follows a short-news vertical pager pattern. Settings in [`shared/src/commonMain/kotlin/com/prod/contentnews/feature/settings/SettingsScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/settings/SettingsScreen.kt) are functional but developer-facing: hidden categories, blocked publisher IDs, blocked keywords, daily digest toggle, and legal links. There is no auth/profile, no ads, no share flow, no language picker, no account sync, and no regional content model yet.

## Product Direction From The References

The screenshots suggest these UI patterns should inspire our app without directly copying them:

- A full-screen swipe feed with strong hero media, clean news cards, source trust, bookmark/share actions, and a clear bottom content/action area.
- A bottom navigation model with Feed, Discover/Search, Home/Top Stories, and Profile/Saved/Settings style destinations.
- A profile area that handles logged-out state, saved articles, settings, feedback, and account actions.
- A settings/options screen with language, notifications, preferences, HD images/data saver, night mode, autoplay, text size, sharing, rating, feedback, terms, privacy, logout, and delete profile.
- A preferences screen based on positive and negative signals: Interested, Not Interested, topics, and content controls.
- Search/discover pages with shortcuts, notifications, insights, topics, trending, bookmarks, unread, and regional content sections.
- Ad placements that are predictable and visually separated from editorial content.

Our design should feel more trustworthy, calmer, and more accessible than the reference app: clearer hierarchy, better spacing, less visual noise, stronger trust labels, and better readability for first-time internet users.

## UX Architecture

Use these top-level destinations:

- `Feed`: personalized vertical news shorts, topic chips, save/share, source trust, and occasional native ad cards.
- `Discover`: search, trending, regional topics, agriculture, prices, government schemes, explainers, and notifications.
- `Saved`: bookmarks, offline reading, read history, collections later.
- `Profile`: logged-out prompt or account profile, preferences, language, settings, feedback, legal, and data controls.

On phones, keep bottom navigation. On tablets, replace the bottom bar with a navigation rail and use wider layouts: feed centered with max width, Discover/Saved as two-column lists, and article detail as list-detail where possible.

```mermaid
flowchart TD
    appShell[App Shell] --> phoneNav[Phone Bottom Navigation]
    appShell --> tabletNav[Tablet Navigation Rail]
    phoneNav --> feed[Feed]
    phoneNav --> discover[Discover]
    phoneNav --> saved[Saved]
    phoneNav --> profile[Profile]
    tabletNav --> feedWide[Centered Feed]
    tabletNav --> discoverWide[Two Column Discover]
    tabletNav --> savedWide[List Detail Saved]
    tabletNav --> profileWide[Settings Panels]
```

## Phase 1: Visual Foundation And Adaptive Shell

Start with the pieces that improve every screen and are low risk.

- Replace default purple theme in [`shared/src/commonMain/kotlin/com/prod/contentnews/ui/theme/Color.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/ui/theme/Color.kt) and [`shared/src/commonMain/kotlin/com/prod/contentnews/ui/theme/Theme.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/ui/theme/Theme.kt) with a news-focused palette: trustworthy blue, high-contrast neutrals, readable dark mode, subtle category accents.
- Replace emoji bottom-nav icons in [`ContentApp.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/ContentApp.kt) with Material/vector icons already available in Compose dependencies if possible; do not add dependencies unless needed.
- Introduce a reusable adaptive layout helper around `BoxWithConstraints` or Compose window sizing inside the shared UI layer.
- Keep bottom navigation for compact screens, use navigation rail for tablet/wide screens, and cap feed card width so it does not stretch badly on tablets.
- Standardize spacing, card radius, elevation, typography, empty states, loading states, and section headers.
- Add content descriptions and touch-target cleanup for accessibility.

## Phase 2: Feed Upgrade

Improve [`FeedScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt) first because it is the main product experience.

- Keep the vertical pager, but redesign `InshortsArticleCard` into a premium card: stronger image gradient, source pill, category chip, published time, headline, summary, trust row, and action row.
- Add bookmark and share actions directly on feed cards. The `FeedViewModel` already has save capability, so this is mostly UI wiring.
- Make text scale gracefully for small phones, large phones, and tablets using max lines and adaptive typography.
- Add a non-intrusive bottom CTA such as `Read full story` instead of relying only on card tap.
- Add a topic strip above or inside the feed for `My Feed`, local language/category chips, agriculture, finance, government schemes, sports, etc.
- Reserve a clean native ad card position after every few stories, but keep ad implementation behind a later monetization phase.

## Phase 3: Discover, Search, And Local Content Hub

Upgrade [`shared/src/commonMain/kotlin/com/prod/contentnews/feature/search/SearchScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/search/SearchScreen.kt) into a broader Discover page.

- Keep search at the top with large touch target and simple copy.
- Add quick actions: Top Stories, Trending, Saved, Unread, Agriculture, Local Prices, Government Schemes, Jobs, Education, Health, Weather.
- Add sections inspired by the screenshots: Notifications, Insights/Explainers, Topics, and Regional Updates.
- For rural users, prioritize practical utility content: mandi prices, crop/weather alerts, subsidy/scheme updates, local jobs, health alerts, education, finance, and government services.
- Keep the first implementation UI-only where data does not exist yet, and wire each section only to existing articles/categories until backend support is added.

## Phase 4: Profile, Auth, Saved, And Sync

Build a Profile destination rather than overloading Settings.

- Logged-out profile: clear benefits such as sync bookmarks, personalized feed, language preferences, and saved articles on any device.
- Auth entry points: Google, phone number, and optionally email. Facebook can wait unless explicitly needed.
- Logged-in profile: avatar, name, saved count, preferences, feedback, settings, logout, delete account.
- Saved screen: improve empty state, add save-from-feed, sorting, offline indicator, and swipe/remove interactions.
- Backend work needed later: replace the current no-op `/v1/sync` in [`backend/api/main.py`](backend/api/main.py) with real account-backed sync for saved/read/preferences.

## Phase 5: Settings And Preferences

Redesign [`SettingsScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/settings/SettingsScreen.kt) into user-friendly settings.

- Rename `Controls` to `Profile` or `Settings` depending on final navigation.
- Add Language, Notifications, Your Preferences, Data Saver/HD Images, Night Mode, Autoplay, Text Size, Share App, Rate App, Feedback, Terms, Privacy, Logout, and Delete Profile.
- Convert `Hide categories` into a friendlier preferences screen with `Interested`, `Not Interested`, and `Neutral` states.
- Stop exposing raw publisher IDs to normal users; use publisher names and source controls.
- Use existing `UserNewsPreferences.favoriteTopics` from [`shared/src/commonMain/kotlin/com/prod/contentnews/core/model/NewsModels.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/core/model/NewsModels.kt) for positive interest selection.
- Keep legal links visible and add transparency around source attribution, summaries, cache, and privacy.

## Phase 6: Localization And Indian Language Strategy

This is required for India-wide and rural launch; UI translation alone is not enough.

- Introduce a shared string resource strategy for Compose Multiplatform instead of hardcoded English strings.
- Add language picker in settings and onboarding.
- Prioritize launch languages: English, Hindi, Marathi, Tamil, Telugu, Bengali, Kannada, Malayalam, Gujarati, Punjabi, Odia, Assamese, Urdu.
- Add localized category labels and localized relative time strings.
- Add content metadata fields later: `language`, `region`, `state`, and possibly `district` for articles.
- Build region/language defaults: if the user chooses Hindi plus Maharashtra, show Hindi UI with Maharashtra-relevant local content where available.
- For agriculture users, support plain language, lower reading complexity, voice/read-aloud later, and low-data image behavior.

## Phase 7: Ads And Monetization

Do not add ads blindly before privacy and UX rules are clear.

- Define ad slots first: feed native card, Discover banner/native section, article detail native card, optional profile/settings promo.
- Keep ads visually labeled and separated from editorial content.
- Add consent flow before personalized ads, especially for Play Store compliance.
- Respect low-data mode and avoid aggressive full-screen interstitials in the news reading flow.
- Update privacy policy if advertising IDs or analytics are introduced.

## Phase 8: Backend And Content Expansion

The UI can only become locally useful if content expands beyond current English tech feeds.

- Add India/regional publishers and trusted government/agriculture sources in [`backend/api/ingest.py`](backend/api/ingest.py).
- Add article language/region fields in backend models and shared models.
- Add feed ranking using preferences, not just filtering.
- Wire preference query params already present in the backend feed API into the mobile client.
- Add practical categories: Agriculture, Mandi Prices, Weather, Government Schemes, Local Jobs, Education, Health, Finance, Women/Safety, Transport, District News.
- Add moderation/trust rules for sensitive political, medical, financial, and legal content.

## Recommended Build Order

1. Adaptive shell, theme, icons, typography, and feed polish.
2. Feed bookmark/share actions and improved saved screen.
3. Profile/settings redesign with preferences and language picker UI.
4. Discover page with local/agriculture sections backed by existing categories first.
5. Shared string resources and initial Indian language support.
6. Auth and real sync.
7. Ads with consent and privacy updates.
8. Regional content backend, agriculture/prices, and ranking.

This order gives a visible world-class UI quickly while avoiding fake features that look complete but do not work behind the scenes.