---
name: Viral Pulse News Overhaul
overview: Transform the app from an Inshorts-style reader into a "Pulse Feed" — a high-dopamine, cross-platform viral news experience with 100-word posts, mixed image/video/GIF cards, country→language selection (all Indian regional languages), a neon 2050 theme, and a backend viral ingestion engine for Reddit/X/Instagram/Facebook.
todos:
  - id: 100-word-summaries
    content: Raise summary cap from 60→100 words in backend (summarize.py) and client (Formatting.kt, FeedScreen.kt); remove filler text hack
    status: pending
  - id: remove-videos-tab
    content: Remove Videos from FeedTopicFilter.kt; optionally replace with Viral tab filter
    status: pending
  - id: neon-theme
    content: Implement Neon Pulse design system in Color.kt, Theme.kt, FeedScreen.kt, ContentApp.kt
    status: pending
  - id: country-language
    content: Build LocaleCatalog with India regional + world countries; fix onboarding to Country→Language cascade
    status: pending
  - id: gif-media-type
    content: Add gif mediaType support in models, ingest, and ArticleHeroMedia for mixed image/GIF/video deck
    status: pending
  - id: reddit-provider
    content: Backend Reddit viral provider with engagement scoring in providers/reddit_provider.py
    status: pending
  - id: viral-ranking
    content: Extend ranking_service.py with viral variant; add engagement fields to ArticleRow and API DTO
    status: pending
  - id: viral-ui
    content: Build ViralHeatRing, PlatformBadges composables; wire to Article model; send rankingVariant=viral from client
    status: pending
  - id: x-meta-providers
    content: "Phase 2/3: X and Meta Graph API providers for cross-platform viral ingestion"
    status: pending
  - id: translation-pipeline
    content: Backend AI translation fallback when native-language content unavailable for selected language
    status: pending
isProject: false
---

# Pulse Feed: 2050 Viral News Overhaul

## Product Vision (Not Inshorts)

**Inshorts** = static cards, one source, calm red/white, 60-word blurbs, category tabs.

**Your app becomes "Pulse Feed"** — a cross-platform **viral heat engine** where every card shows *where* something is exploding (Reddit, X, Instagram, Facebook, news) and *how hot* it is right now.

```mermaid
flowchart TB
  subgraph ingest [Viral Ingestion Layer]
    Reddit[Reddit API + subreddit RSS]
    X[X API / Nitter RSS fallback]
    Meta[Meta Graph API]
    NewsAPI[Existing RSS + News APIs]
  end
  subgraph brain [Pulse Brain Backend]
    Normalize[Normalize to ArticleRow]
    Cluster[Cross-platform clustering]
    Score[Viral Score Engine]
    Summarize[100-word AI summary]
    Translate[Language pipeline]
  end
  subgraph app [Pulse Feed App]
    CountryLang[Country then Language picker]
    MixedMedia[Image / GIF / Video cards]
    HeatUI[Neon heat HUD + platform badges]
    SwipeDeck[Vertical pulse deck]
  end
  ingest --> Normalize --> Cluster --> Score --> Summarize --> Translate
  Translate --> app
```

### Signature UX features (differentiators)

| Feature | What it does |
|---------|--------------|
| **Heat Ring** | Animated ring around each card showing viral velocity (0–100) |
| **Platform Badges** | "🔥 Reddit + X" chips — same story clustered across platforms |
| **Pulse Deck** | Vertical swipe stays, but cards mix image / auto-loop GIF / muted video — no separate Videos tab |
| **Breaking Pulse** | Full-width neon flash bar when cross-platform velocity spikes |
| **Source Radar** | Small icon row: which platforms are driving this story |
| **Dopamine CTA** | "Ride the wave →" instead of "Tap to read more" |

---

## Phase 1 — Quick Fixes (1–2 days)

These are surgical changes to address your screenshot issues immediately.

### 1A. Show up to 100 words per post

**Root cause:** Backend caps summaries at **60 words** ([`backend/api/summarize.py`](backend/api/summarize.py) `to_sixty_words`), and the feed card uses `maxLines = 8` which visually truncates even padded filler text ([`FeedScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt)).

**Changes:**
- Backend: rename `to_sixty_words` → `to_hundred_words` (cap at 100 words) in [`summarize.py`](backend/api/summarize.py) and all callers in [`publish_service.py`](backend/api/publish_service.py)
- Client: `toSixtyWordSummary()` → `toHundredWordSummary()` in [`Formatting.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/util/Formatting.kt) and [`ArticleSummaryDisplay.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/util/ArticleSummaryDisplay.kt)
- Feed: **remove** the `fillReadingSpace()` filler hack in `feedBodyText()` — show real summary only, capped at 100 words
- Feed card: increase body `maxLines` to ~14–16 or use `BasicText` with no hard line cap (let 100 words flow naturally)
- Re-ingest existing articles so summaries expand (one-time backend migration task)

### 1B. Remove "Videos" tab

**Changes in** [`FeedTopicFilter.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedTopicFilter.kt):
- Remove `"Videos"` from `allFeedTopicLabels` and `buildFeedTopicLabels()`
- Remove the `topic == "Videos"` filter branch
- Videos/GIFs stay **inline in the main feed** via existing `mediaType` + `ArticleHeroMedia` (already supports ExoPlayer + YouTube)

### 1C. Mixed media in feed (image + video/GIF in same deck)

Already 80% built. Enhance:
- Add `mediaType = "gif"` support in [`NewsModels.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/core/model/NewsModels.kt) and [`ArticleHeroMedia.android.kt`](shared/src/androidMain/kotlin/com/prod/contentnews/feature/feed/ArticleHeroMedia.android.kt) — Coil can load GIFs; ExoPlayer handles MP4 loops
- Backend ingest: detect GIF URLs from Reddit/X oEmbed and set `media_type=gif`
- Target mix: ~70% image, ~20% GIF/short loop, ~10% video (configurable server-side)

---

## Phase 2 — "2050 Dopamine" Theme (2–3 days)

Replace the Inshorts red-on-white palette in [`Color.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/ui/theme/Color.kt) and [`Theme.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/ui/theme/Theme.kt).

### New design system: **Neon Pulse**

| Token | Value | Usage |
|-------|-------|-------|
| `PulseVoid` | `#0A0A12` | Feed canvas (dark default) |
| `PulseSurface` | `#14141F` | Card surface |
| `PulseMagenta` | `#FF00E5` | Primary accent, selected tabs |
| `PulseCyan` | `#00F5FF` | Secondary accent, links |
| `PulseLime` | `#B8FF00` | Viral heat high |
| `PulseAmber` | `#FF6B00` | Breaking / urgency |
| `PulseGlass` | `rgba(255,255,255,0.06)` | Card borders |

**UI changes:**
- Default to **dark mode** for feed (light mode optional in settings)
- [`FeedScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt): gradient card borders, heat ring composable, platform badge chips
- [`ContentApp.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/ContentApp.kt): neon bottom nav with glow on active tab
- [`OnboardingScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/onboarding/OnboardingScreen.kt): animated gradient splash (already has gradient — retune to neon)
- New composable: `ViralHeatRing(score: Float)` — animated `Canvas` arc
- New composable: `PlatformBadges(sources: List<String>)` — Reddit/X/IG/FB icons

---

## Phase 3 — Country → Language System (3–5 days)

### Current state
- 6 regions, 13 Indian languages in [`NewsModels.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/core/model/NewsModels.kt)
- Onboarding order: Language **then** Region (backwards for your requirement)
- Language only filters API content; UI strings are English-only

### New model

```kotlin
// New file: core/model/LocaleCatalog.kt
data class Country(val isoCode: String, val displayName: String, val flag: String)
data class LocaleLanguage(val tag: String, val nativeName: String, val englishName: String)

object LocaleCatalog {
  fun languagesForCountry(iso: String): List<LocaleLanguage>
  val indiaLanguages: List<LocaleLanguage>  // all 22 scheduled + English + Urdu
}
```

**India languages to include** (expand beyond current 13):
Hindi, Bengali, Telugu, Marathi, Tamil, Urdu, Gujarati, Kannada, Malayalam, Odia, Punjabi, Assamese, plus Kashmiri, Konkani, Manipuri, Nepali, Sanskrit, Santali, Sindhi, Bodo, Dogri, Maithili — **23 official + English**.

**Top countries for launch** (expandable JSON catalog):
India, US, UK, UAE, Canada, Australia, Germany, France, Japan, Brazil, Indonesia, Pakistan, Bangladesh, Nepal, Sri Lanka — each with native language list from ISO 639 + CLDR data.

### UX flow (fix onboarding)

```mermaid
flowchart LR
  A[Splash] --> B[Pick Country]
  B --> C[Pick Language from country list]
  C --> D[Pick Topics]
  D --> E[Pulse Feed]
```

**Files to change:**
- New [`LocaleCatalog.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/core/model/LocaleCatalog.kt) with bundled JSON [`locale_catalog.json`](shared/src/commonMain/composeResources/files/locale_catalog.json)
- [`NewsModels.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/core/model/NewsModels.kt): replace `NewsRegion` + flat `AppLanguage` with `selectedCountry` + `selectedLanguage` in `UserNewsPreferences`
- [`OnboardingScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/onboarding/OnboardingScreen.kt): Country step **before** Language; language list filtered dynamically
- [`SettingsScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/settings/SettingsScreen.kt): same country→language cascade
- [`UserPreferencesDataStore.kt`](shared/src/androidMain/kotlin/com/prod/contentnews/core/preferences/UserPreferencesDataStore.kt): persist new fields
- [`KtorNewsRemoteDataSource.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/core/network/KtorNewsRemoteDataSource.kt): send `country` + `language` query params

### Content language strategy (default: both)

1. **Native sources first** — ingest Hindi/Tamil/Telugu RSS feeds per region (backend)
2. **AI translation fallback** — when native summary missing, translate headline + summary to selected language via backend LLM pipeline
3. **UI localization later** — Phase 3 focuses on content; app chrome stays English initially, then expand [`AppStrings.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/core/localization/AppStrings.kt)

---

## Phase 4 — Viral Ingestion Engine (5–10 days, backend-heavy)

This is the core innovation. Extend the existing ingest architecture in [`ingest.py`](backend/api/ingest.py).

### 4A. New data fields on `ArticleRow` ([`models.py`](backend/api/models.py))

```python
platform_origin: str          # "reddit" | "x" | "instagram" | "facebook" | "rss" | "newsapi"
engagement_score: float       # normalized 0-1
engagement_raw: JSON          # {upvotes, retweets, likes, comments}
viral_velocity: float         # rate of engagement growth / hour
cross_platform_cluster_id: str
```

Expose in API DTO [`NewsApiContract.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/core/network/NewsApiContract.kt) → map to `Article` model for UI badges + heat ring.

### 4B. Platform providers (phased, keys in backend `.env`)

| Platform | Phase | Method | Env key |
|----------|-------|--------|---------|
| **Reddit** | 1 (MVP) | Official API + subreddit RSS fallback | `REDDIT_CLIENT_ID`, `REDDIT_CLIENT_SECRET` |
| **X (Twitter)** | 2 | X API v2 recent search | `X_BEARER_TOKEN` |
| **Instagram** | 3 | Meta Graph API (Business/Creator posts) | `META_ACCESS_TOKEN` |
| **Facebook** | 3 | Meta Graph API pages feed | `META_ACCESS_TOKEN` |
| **News/RSS** | Now | Already working | — |

**New files:**
- [`backend/api/providers/reddit_provider.py`](backend/api/providers/reddit_provider.py)
- [`backend/api/providers/x_provider.py`](backend/api/providers/x_provider.py)
- [`backend/api/providers/meta_provider.py`](backend/api/providers/meta_provider.py)
- Register in `API_PROVIDERS` + `PROVIDER_FETCHERS` in [`ingest.py`](backend/api/ingest.py)

Each provider returns normalized `ArticleRow` with `platform_origin`, engagement metrics, and media URLs (image/video/GIF).

### 4C. Viral Score Engine (extend existing ranking)

Current ranking in [`ranking_service.py`](backend/api/ranking_service.py) uses `freshness 40% + importance 30% + trending 20% + personalization 10%`.

**New "viral" ranking variant** (`rankingVariant=viral` query param — already supported in [`main.py`](backend/api/main.py) but unused by client):

```python
VIRAL_WEIGHTS = {
    "viral_velocity": 0.35,
    "engagement_score": 0.25,
    "cross_platform": 0.20,   # same story on 2+ platforms = boost
    "freshness": 0.15,
    "source_trust": 0.05,
}
```

- Cross-platform clustering: extend [`cluster_service.py`](backend/api/cluster_service.py) to match stories by URL domain + headline similarity (existing cluster logic) **across** `platform_origin`
- Client sends `rankingVariant=viral` from [`KtorNewsRemoteDataSource.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/core/network/KtorNewsRemoteDataSource.kt)

### 4D. Replace "Videos" tab with **"Viral"** tab

Instead of removing topic filtering entirely, swap Videos → **Viral** in [`FeedTopicFilter.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedTopicFilter.kt):
- Filter: `engagement_score > 0.6` OR `viral_velocity > threshold` OR `cross_platform_cluster` has 2+ sources
- This gives users a dedicated dopamine lane without separating video content

---

## Phase 5 — Feed UX Polish (3–4 days)

### Card redesign in [`FeedScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt)

```
┌─────────────────────────────┐
│  [Heat Ring]  HERO MEDIA    │  ← image / GIF loop / muted video
│  🔴 Reddit  🔵 X  📸 IG     │  ← platform badges
├─────────────────────────────┤
│  HEADLINE (bold, 2-3 lines) │
│  Body text up to 100 words  │
│  9 min ago · 9to5Google     │
├─────────────────────────────┤
│  ▶ Ride the wave →          │  ← neon CTA bar
└─────────────────────────────┘
```

- Haptic feedback on swipe (Android `HapticFeedbackType.LongPress` on page change)
- Prefetch next 2 cards' media (already exists — extend to GIF/video)
- WiFi-only video toggle (already in preferences: `videoWifiOnly`)

### New Discover tab enhancement
- "Trending Now" section powered by `rankingVariant=viral`
- Platform filter chips: All / Reddit / X / Instagram / Facebook

---

## Architecture: End-to-end data flow

```mermaid
sequenceDiagram
  participant User
  participant App as PulseFeedApp
  participant API as BackendAPI
  participant Reddit
  participant X as X_API
  participant Rank as ViralRanker

  User->>App: Select India → Hindi
  App->>API: GET /v1/feed?country=in&language=hi&rankingVariant=viral
  API->>Reddit: Fetch hot posts
  API->>X: Fetch trending tweets
  Reddit-->>API: Posts + engagement
  X-->>API: Tweets + engagement
  API->>Rank: Cluster + score + summarize 100 words
  Rank-->>API: Ranked articles
  API-->>App: Feed page with viral metadata
  App-->>User: Pulse cards with heat ring + badges
```

---

## File change summary

| Area | Key files |
|------|-----------|
| 100-word content | `summarize.py`, `Formatting.kt`, `FeedScreen.kt` |
| Remove Videos tab | `FeedTopicFilter.kt` |
| Neon theme | `Color.kt`, `Theme.kt`, `FeedScreen.kt`, `ContentApp.kt` |
| Country→Language | `LocaleCatalog.kt`, `NewsModels.kt`, `OnboardingScreen.kt`, `SettingsScreen.kt` |
| Viral backend | `providers/*.py`, `ingest.py`, `models.py`, `ranking_service.py` |
| Viral UI | `NewsModels.kt`, `NewsApiContract.kt`, `FeedScreen.kt`, new `ViralHeatRing.kt` |
| API client | `KtorNewsRemoteDataSource.kt` |

---

## Recommended implementation order

1. **100 words + remove Videos tab** — immediate visible fix
2. **Neon theme** — instant "not Inshorts" feel
3. **Country→Language onboarding** — India regional languages
4. **Reddit viral provider** — first cross-platform source (easiest API)
5. **Viral ranking + Heat Ring UI** — dopamine core loop
6. **X + Meta providers** — expand platform coverage
7. **GIF media type + mixed deck polish**

---

## API keys you'll need (backend `.env`)

```env
# Phase 1 viral
REDDIT_CLIENT_ID=...
REDDIT_CLIENT_SECRET=...

# Phase 2
X_BEARER_TOKEN=...

# Phase 3
META_ACCESS_TOKEN=...
META_APP_ID=...

# Translation (optional)
OPENAI_API_KEY=...   # or existing summarize provider
```

Reddit and X have free tiers sufficient for MVP. Meta requires a developer app + business verification for Instagram/Facebook public content.

---

## Risks and mitigations

| Risk | Mitigation |
|------|------------|
| Social API rate limits / cost | Reddit RSS fallback; cache aggressively; batch ingest every 5 min via existing Celery ([`tasks.py`](backend/api/tasks.py)) |
| Instagram/Facebook API restrictions | Start with Reddit + X; Meta phase 3; show news-sourced viral stories in interim |
| Short summaries from RSS | Backend OG-description fetch (already in `summarize.py`) + AI expand to 100 words |
| APK size with 22+ languages | Content filtering only in V1; UI strings English; no per-locale `strings.xml` yet |
| ToS for scraping | Use official APIs only; no client-side scraping |
