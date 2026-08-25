# 02 — Architecture

## High-level system

```mermaid
flowchart LR
    subgraph publishers [Publisher RSS feeds]
        TC[TechCrunch]
        HN[Hacker News]
        BBC[BBC Tech]
        Others[~21 more]
    end

    subgraph vps [VPS 76.13.25.110]
        Ingest[ingest.py]
        PG[(PostgreSQL)]
        API[FastAPI :8000]
        Ingest --> PG
        PG --> API
    end

    subgraph android [Android App]
        Ktor[Ktor HTTP client]
        Room[(Room SQLite)]
        UI[Compose UI]
        Ktor --> Room
        Room --> UI
    end

    publishers --> Ingest
    API -->|GET /v1/feed| Ktor
    UI -->|Tap| Browser[Original article URL]
```

---

## Content pipeline

1. **Ingest** (`backend/api/ingest.py`) — every **10 min** (configurable):
   - Fetches ~24 RSS feeds
   - Deduplicates by headline
   - Trims summaries to **60 words**
   - Enriches weak summaries from **Open Graph description** (`backend/api/summarize.py`)
   - Fetches hero images (RSS → OG image → proxy endpoint)
   - Prunes articles older than 45 days

2. **API** (`backend/api/main.py`) — serves JSON to the app

3. **App refresh** — `RefreshNewsUseCase` → `RoomArticleRepository.refresh()`:
   - Downloads feed from API
   - Replaces unsaved articles in Room
   - Preserves saved/read flags

4. **UI** — observes Room via Flow; offline-first

---

## Android app layers

```mermaid
flowchart TB
    subgraph ui [Presentation]
        FeedScreen
        SearchScreen
        SavedScreen
        ArticleScreen
        SettingsScreen
        VM[ViewModels]
    end

    subgraph domain [Domain]
        UC[Use Cases]
        RepoI[Repository interfaces]
    end

    subgraph data [Data]
        Room[RoomArticleRepository]
        DS[DataStoreUserPreferencesRepository]
        Ktor[KtorNewsRemoteDataSource]
    end

    FeedScreen --> VM --> UC --> RepoI
    RepoI --> Room
    RepoI --> DS
    Room --> Ktor
```

| Layer | Location | Responsibility |
|-------|----------|----------------|
| **UI** | `shared/.../feature/*` | Compose screens, navigation |
| **ViewModel** | `shared/.../feature/*/*ViewModel.kt` | UI state, calls use cases |
| **Domain** | `shared/.../core/domain/` | Use cases, repository contracts |
| **Models** | `shared/.../core/model/` | `Article`, `NewsCategory`, preferences |
| **Network** | `shared/.../core/network/` | Ktor client, DTOs, mappers |
| **Database** | `shared/.../androidMain/.../database/` | Room entities, DAO, repository impl |
| **Preferences** | `shared/.../androidMain/.../datastore/` | Category/publisher blocks |
| **Shell** | `androidApp/` | Application, WorkManager, BuildConfig |

---

## Dependency injection

- **Android:** `AppContainer` → `createAndroidAppDependencies()` in `AndroidAppDependencies.kt`
- **Singleton:** `ContentNewsApplication` holds `appContainer`
- **Compose:** screens receive `AppDependencies` (use cases, `apiBaseUrl`)

No Hilt/Koin — manual graph for KMP simplicity.

---

## Background sync

| Component | File | Behavior |
|-----------|------|----------|
| WorkManager | `androidApp/.../sync/RefreshNewsWorker.kt` | Periodic refresh (**2 h**) |
| Scheduler | `androidApp/.../sync/NewsSyncScheduler.kt` | Enqueues worker |
| Startup | `AppContainer.initialize()` | Schedules sync + initial refresh |

---

## API contract (summary)

| Endpoint | Purpose |
|----------|---------|
| `GET /health` | Liveness check |
| `GET /v1/feed` | Paginated articles (newest first) |
| `GET /v1/search?q=` | Search headlines/summary/publisher |
| `GET /v1/articles/{id}/image` | Hero image proxy |
| `POST /v1/sync` | V1 stub — acknowledges prefs (no server storage yet) |

Full field list: [CHEATSHEET.md](CHEATSHEET.md#api-quick-reference)

---

## Article licenses (content model)

| License | Meaning | Summary in app |
|---------|---------|----------------|
| `RssTeaser` | RSS `<description>` teaser + link-out. Not a licence. | Up to 60-word teaser |
| `MetadataOnly` | Headline + link only (e.g. Hacker News) | No body text; trust badge |
| `LicensedSummary` | Legacy API value | Remapped to RssTeaser in the client |

Displayed in `ArticleTrustPanel` and filtered via `Article.feedSummaryText()`.

---

## iOS status

`iosApp/` + `shared/iosMain` exist with **in-memory stubs** — not production-ready. **V1 is Android-only.**

---

## Key design decisions

| Decision | Rationale |
|----------|-----------|
| Offline-first Room cache | Fast feed, works after first sync |
| Link-out to publishers | Copyright-safe; no full article scraping |
| Self-hosted API | Control feeds, dedupe, compliance |
| KMP `shared` module | Future iOS; single UI/domain codebase |
| No AI summarization | Cost/compliance; RSS + OG descriptions only |

---

## Related

- [03-repository-map.md](03-repository-map.md) — file locations
- [08-adding-features.md](08-adding-features.md) — extend the stack
