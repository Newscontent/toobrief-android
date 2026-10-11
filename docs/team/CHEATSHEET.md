# Cheat Sheet — TooBrief

Quick reference for daily work.  
Repo: `https://github.com/Newscontent/toobrief-android`

---

## Git

```bash
git clone https://github.com/Newscontent/toobrief-android.git
cd toobrief-android
git checkout main && git pull
git checkout -b feature/my-change
git add . && git commit -m "Describe why."
git push -u origin feature/my-change
```

---

## Android build & test

```bash
# Windows
gradlew.bat :shared:testAndroidHostTest
gradlew.bat :androidApp:assembleDebug
gradlew.bat :androidApp:lintDebug

# macOS/Linux
./gradlew :shared:testAndroidHostTest
./gradlew :androidApp:assembleDebug
./gradlew :androidApp:lintDebug
```

**APK:** `androidApp/build/outputs/apk/debug/androidApp-debug.apk`  
**Package ID:** `com.prod.contentnews`  
**Display name:** TooBrief

---

## Backend (separate repo)

API code and Docker live in [toobrief-backend](https://github.com/Newscontent/toobrief-backend), not in this checkout.

```bash
git clone https://github.com/Newscontent/toobrief-backend.git
cd toobrief-backend
cp .env.example .env
./deploy-api-only.sh
curl http://127.0.0.1:8000/health
```

Admin UI: https://api.toobrief.com/admin (alias: https://admin.toobrief.com/admin)

---

## Production API

| URL | Purpose |
|-----|---------|
| `https://api.toobrief.com/health` | Health |
| `https://api.toobrief.com/v1/feed?pageSize=30` | Feed |
| `https://api.toobrief.com/v1/search?q=kotlin` | Search |
| `https://api.toobrief.com/v1/articles/{id}/image` | Hero image |

---

## API quick reference

### `GET /v1/feed`

| Query param | Default | Description |
|-------------|---------|-------------|
| `pageSize` | 30 | 1–100 |
| `cursor` | — | Article id for pagination |
| `hiddenCategories` | — | Comma-separated |
| `blockedPublisherIds` | — | Comma-separated |
| `blockedKeywords` | — | Comma-separated |

### Article JSON fields

`id`, `headline`, `summary`, `originalUrl`, `publisherId`, `publisherName`, `publisherHomeUrl`, `publishedAtEpochMillis`, `category`, `readingTimeMinutes`, `imageUrl`, `license`

---

## VPS / deploy

Backend deploy is **not** from this repo. See [toobrief-backend](https://github.com/Newscontent/toobrief-backend) (`workflow_dispatch` deploy). VPS checkout: `/opt/toobrief-backend` (some hosts also use `/opt/trusted-news/toobrief-backend`).

---

## Legal URLs

| Page | URL |
|------|-----|
| Privacy | https://toobrief.com/privacy |
| Terms | https://toobrief.com/terms |
| Takedown | legal@toobrief.com |

**Canonical site/legal:** [toobrief-website](https://github.com/Newscontent/toobrief-website) (Frontend-website). Copies under `docs/` in this repo are historical — edit the website repo.

---

## Key file paths

| What | Path |
|------|------|
| API URL (prod) | `androidApp/build.gradle.kts` |
| RSS / API / ingest | [toobrief-backend](https://github.com/Newscontent/toobrief-backend) `api/` |
| Feed UI | `shared/.../feature/feed/FeedScreen.kt` |
| Use cases | `shared/.../core/domain/NewsUseCases.kt` |
| Room DB | `shared/.../androidMain/.../database/` |
| CI Android | `.github/workflows/android-ci.yml` |
| Team docs | `docs/team/README.md` |

---

## GitHub secrets (names only)

Android release: `RELEASE_KEYSTORE_BASE64` · `KEYSTORE_PASSWORD` · `KEY_ALIAS` · `KEY_PASSWORD` · `GOOGLE_SERVICES_JSON`

Backend VPS secrets live on **toobrief-backend**, not here. Details: `docs/GITHUB_SECRETS.md`

---

## Release tag

```bash
git tag v1.0.0
git push origin v1.0.0
# Download AAB from GitHub Actions → Play Console
```

---

## Emulator → local API

`NEWS_API_BASE_URL` = `http://10.0.2.2:8000` (debug only, do not ship). Run the API from **toobrief-backend**.
