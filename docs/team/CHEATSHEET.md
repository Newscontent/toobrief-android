# Cheat Sheet — Trusted News

Quick reference for daily work.  
Repo: `https://github.com/Newscontent/trusted-news`

---

## Git

```bash
git clone https://github.com/Newscontent/trusted-news.git
cd trusted-news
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
**Display name:** Trusted News

---

## Backend (local Docker)

```bash
cd backend
cp .env.example .env
./deploy-api-only.sh
curl http://127.0.0.1:8000/health
curl "http://127.0.0.1:8000/v1/feed?pageSize=5"
```

---

## Production API

| URL | Purpose |
|-----|---------|
| `https://api.cubicalrants.cloud/health` | Health |
| `https://api.cubicalrants.cloud/v1/feed?pageSize=30` | Feed |
| `https://api.cubicalrants.cloud/v1/search?q=kotlin` | Search |
| `https://api.cubicalrants.cloud/v1/articles/{id}/image` | Hero image |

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

## VPS (manual)

```bash
ssh root@76.13.25.110
cd /opt/trusted-news && git pull origin main
cd backend && docker compose up -d postgres api
docker compose logs -f api
```

---

## Legal URLs

| Page | URL |
|------|-----|
| Privacy | https://cubicalrants.cloud/privacy |
| Terms | https://cubicalrants.cloud/terms |
| Takedown | legal@cubicalrants.cloud |

**Source files:** `docs/privacy-policy.html`, `docs/terms-of-service.html`

---

## Key file paths

| What | Path |
|------|------|
| API URL (prod) | `androidApp/build.gradle.kts` |
| RSS sources | `backend/api/ingest.py` |
| Summaries | `backend/api/summarize.py` |
| API routes | `backend/api/main.py` |
| Feed UI | `shared/.../feature/feed/FeedScreen.kt` |
| Use cases | `shared/.../core/domain/NewsUseCases.kt` |
| Room DB | `shared/.../androidMain/.../database/` |
| CI Android | `.github/workflows/android-ci.yml` |
| CI Deploy | `.github/workflows/deploy-backend.yml` |
| Team docs | `docs/team/README.md` |

---

## GitHub secrets (names only)

`VPS_HOST` · `VPS_USER` · `VPS_SSH_KEY` · `RELEASE_KEYSTORE_BASE64` · `KEYSTORE_PASSWORD` · `KEY_ALIAS` · `KEY_PASSWORD` · `GOOGLE_SERVICES_JSON`

Details: `docs/GITHUB_SECRETS.md`

---

## Release tag

```bash
git tag v1.0.0
git push origin v1.0.0
# Download AAB from GitHub Actions → Play Console
```

---

## Emulator → local API

`NEWS_API_BASE_URL` = `http://10.0.2.2:8000` (debug only, do not ship)
