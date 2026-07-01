# 03 — Repository Map

Where everything lives in `trusted-news`.

---

## Top-level tree

```
trusted-news/
├── androidApp/              # Android application module
├── shared/                    # Kotlin Multiplatform (UI + domain + data)
├── backend/                   # FastAPI + Docker + deploy scripts
├── docs/                      # Project & team documentation
│   ├── team/                  # ← YOU ARE HERE (onboarding pack)
│   ├── SETUP.md
│   ├── GITHUB_SECRETS.md
│   ├── privacy-policy.html
│   └── terms-of-service.html
├── iosApp/                    # SwiftUI shell (experimental)
├── .github/workflows/         # CI/CD
├── gradle/libs.versions.toml  # Dependency versions
├── settings.gradle.kts        # Modules: androidApp, shared
├── keystore.properties.example
└── README.md
```

---

## Android app (`androidApp/`)

| Path | Purpose |
|------|---------|
| `build.gradle.kts` | `applicationId`, API URL, signing, ProGuard |
| `src/main/AndroidManifest.xml` | Permissions, Application class |
| `src/main/kotlin/.../ContentNewsApplication.kt` | App entry, Coil image loader, Firebase |
| `src/main/kotlin/.../AppContainer.kt` | DI singleton, WorkManager init |
| `src/main/kotlin/.../MainActivity.kt` | Compose host |
| `src/main/kotlin/.../sync/` | Background news refresh |
| `src/main/res/xml/network_security_config.xml` | HTTPS + emulator cleartext |
| `proguard-rules.pro` | Release shrinking rules |
| `google-services.json` | **Gitignored** — Firebase |

### BuildConfig fields (`androidApp/build.gradle.kts`)

| Field | Production value |
|-------|------------------|
| `NEWS_API_BASE_URL` | `https://api.cubicalrants.cloud` |
| `USE_FAKE_NEWS` | `false` |
| `ENABLE_CRASHLYTICS` | `true` if `google-services.json` exists |

---

## Shared module (`shared/`)

| Path | Purpose |
|------|---------|
| `src/commonMain/.../feature/feed/` | Main feed UI + ViewModel |
| `src/commonMain/.../feature/search/` | Search |
| `src/commonMain/.../feature/saved/` | Saved articles |
| `src/commonMain/.../feature/article/` | Article detail |
| `src/commonMain/.../feature/settings/` | Preferences + legal links |
| `src/commonMain/.../core/domain/` | Use cases, `FeedRefreshResult` |
| `src/commonMain/.../core/model/` | `Article`, `LaunchCatalog` |
| `src/commonMain/.../core/network/` | Ktor, API DTOs |
| `src/commonMain/.../util/` | `toSixtyWordSummary`, `heroImageModel`, `feedSummaryText` |
| `src/androidMain/.../core/database/` | Room DB (`trusted-news.db` on device) |
| `src/androidMain/.../core/datastore/` | User preferences |
| `src/commonTest/` | Unit tests |

### On-device storage

| Store | File / API | Contents |
|-------|------------|----------|
| Room | `trusted-news.db` | Articles (headline, summary, image URL, saved, read) |
| DataStore | `preferences` | Hidden categories, blocked publishers/keywords |

---

## Backend (`backend/`)

| Path | Purpose |
|------|---------|
| `api/main.py` | FastAPI routes |
| `api/ingest.py` | RSS sources list + ingest job |
| `api/summarize.py` | 60-word + OG description enrichment |
| `api/models.py` | SQLAlchemy `ArticleRow` |
| `api/Dockerfile` | API container image |
| `api/requirements.txt` | Python dependencies |
| `docker-compose.yml` | Postgres + API (+ optional Caddy) |
| `docker-compose.api-only.yml` | No Caddy — use when port 80 is taken |
| `deploy.sh` / `deploy-api-only.sh` | Manual deploy scripts |
| `sync-legal-pages.sh` | Copy legal HTML to VPS web root |
| `nginx-api.conf.example` | Nginx reverse proxy for HTTPS |
| `.env` | **Gitignored** — secrets on VPS |
| `.env.example` | Template |

### RSS sources

Edit **`backend/api/ingest.py`** → `FEED_SOURCES` list.  
After deploy, ingest runs automatically every `INGEST_INTERVAL_MINUTES` (default **10**).

Also update **`shared/.../core/model/LaunchCatalog.kt`** if you add new categories.

---

## CI/CD (`.github/workflows/`)

| Workflow | Trigger | Output |
|----------|---------|--------|
| `android-ci.yml` | Push/PR to `main`, `develop` | Tests, lint, debug APK artifact |
| `android-ci.yml` | Tag `v*` | Release AAB artifact |
| `deploy-backend.yml` | Push to `main` when `backend/**` changes | SSH deploy to VPS |

---

## Secrets & gitignored files

| File | Location | Committed? |
|------|----------|------------|
| `keystore.properties` | Repo root | **No** |
| `release.keystore` | Repo root | **No** |
| `google-services.json` | `androidApp/` | **No** |
| `backend/.env` | `backend/` | **No** |
| `local.properties` | Repo root | **No** |
| GitHub Actions secrets | GitHub UI | N/A |

See [../GITHUB_SECRETS.md](../GITHUB_SECRETS.md).

---

## Production infrastructure

| Resource | Value |
|----------|-------|
| VPS IP | `76.13.25.110` |
| API domain | `api.cubicalrants.cloud` |
| Main site / legal | `cubicalrants.cloud` |
| Repo on VPS | `/opt/trusted-news` (or nested `trusted-news/trusted-news`) |
| API port (internal) | `8000` |
| Legal HTML on VPS | `/var/www/trusted-news-legal/` |

---

## Documentation map

| Doc | Path |
|-----|------|
| Team onboarding hub | `docs/team/README.md` |
| Founder setup | `docs/SETUP.md` |
| CI secrets | `docs/GITHUB_SECRETS.md` |
| Privacy policy (source) | `docs/privacy-policy.html` |
| Terms (source) | `docs/terms-of-service.html` |
| In-app legal URLs | `SettingsScreen.kt` → `LegalUrls` object |
