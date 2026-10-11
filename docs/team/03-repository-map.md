# 03 — Repository Map

Where everything lives in `toobrief-android` (GitHub name; older checkouts may still use folder name `trusted-news`).

---

## Top-level tree

```
toobrief-android/
├── androidApp/              # Android application module
├── shared/                  # Kotlin Multiplatform (UI + domain + data)
├── docs/                    # Project & team documentation
│   ├── team/                # ← YOU ARE HERE (onboarding pack)
│   ├── releases/            # Dated ship notes
│   ├── GITHUB_SECRETS.md
│   └── website/             # Reference copy — canonical site is toobrief-website
├── iosApp/                  # SwiftUI shell (experimental)
├── .github/workflows/       # Android CI (backend deploy moved)
├── gradle/libs.versions.toml
├── settings.gradle.kts      # Modules: androidApp, shared
├── keystore.properties.example
└── README.md
```

Backend API/Docker live in **[toobrief-backend](https://github.com/Newscontent/toobrief-backend)** — not under this tree. A leftover local `backend/` directory (if present) is gitignored; do not re-add it.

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
| `NEWS_API_BASE_URL` | `https://api.toobrief.com` |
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

## Backend (separate repo)

| Repo | Purpose |
|------|---------|
| [toobrief-backend](https://github.com/Newscontent/toobrief-backend) | FastAPI, ingest, Celery, Docker |
| [toobrief-admin](https://github.com/Newscontent/toobrief-admin) | Admin SPA at https://api.toobrief.com/admin |

Edit RSS sources and API routes there — not in this Android checkout.

---

## CI/CD (`.github/workflows/`)

| Workflow | Trigger | Output |
|----------|---------|--------|
| `android-ci.yml` | Push/PR to `main`, `develop` | Tests, lint, debug APK artifact |
| `android-ci.yml` | Tag `v*` | Release AAB artifact |
| `deploy-backend.yml` | Manual | **No-op** — deploy moved to toobrief-backend |

---

## Secrets & gitignored files

| File | Location | Committed? |
|------|----------|------------|
| `keystore.properties` | Repo root | **No** |
| `release.keystore` | Repo root | **No** |
| `google-services.json` | `androidApp/` | **No** |
| `local.properties` | Repo root | **No** |
| `*.handoff` | Repo root | **No** |
| GitHub Actions secrets | GitHub UI | N/A |

See [../GITHUB_SECRETS.md](../GITHUB_SECRETS.md).

---

## Production infrastructure

| Resource | Value |
|----------|-------|
| API domain | `https://api.toobrief.com` |
| Admin | `https://api.toobrief.com/admin` |
| Main site / legal | `https://toobrief.com` ([toobrief-website](https://github.com/Newscontent/toobrief-website)) |
| Backend on VPS | `/opt/toobrief-backend` |
| Package ID | `com.prod.contentnews` |

---

## Documentation map

| Doc | Path |
|-----|------|
| Team onboarding hub | `docs/team/README.md` |
| CI secrets (Android) | `docs/GITHUB_SECRETS.md` |
| App Links | `docs/APP_LINKS_SETUP.md` |
| Dated release notes | `docs/releases/` |
| Product map | [toobrief-docs](https://github.com/Newscontent/toobrief-docs) |
