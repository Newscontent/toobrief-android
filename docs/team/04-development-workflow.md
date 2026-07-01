# 04 — Development Workflow

How we work day-to-day — branch, code, review, merge.

---

## Branch strategy

| Branch | Purpose |
|--------|---------|
| `main` | Production-ready; auto-deploys backend |
| `develop` | Optional integration branch (CI runs tests) |
| `feature/*` | New features |
| `fix/*` | Bug fixes |

**Rule:** No direct pushes to `main` without review once branch protection is enabled.

---

## Standard workflow

```bash
git checkout main
git pull origin main
git checkout -b feature/short-description

# ... make changes ...

./gradlew :shared:testAndroidHostTest
./gradlew :androidApp:assembleDebug

git add .
git commit -m "Add short description of why."
git push -u origin feature/short-description
```

Open a **Pull Request** on GitHub → wait for **Android CI** green → get review → merge.

---

## Commit message style

Follow existing history:

```
Fix feed freshness and disable fake news in debug builds.
Add 60-word summaries via RSS and OG descriptions, without AI.
Improve feed images, refresh UX, and expand RSS sources.
```

- One line summary (imperative mood)
- Optional body explaining *why*
- Focus on product impact, not file lists

---

## Android development tips

### Module boundaries

| Change type | Edit in |
|-------------|---------|
| New screen | `shared/.../feature/` |
| Business logic | `shared/.../core/domain/` |
| API parsing | `shared/.../core/network/` |
| Database | `shared/.../androidMain/.../database/` |
| App-only (WorkManager, BuildConfig) | `androidApp/` |

### API URL

Production URL is in `androidApp/build.gradle.kts` → `NEWS_API_BASE_URL`.  
Passed to UI via `AppDependencies.apiBaseUrl`.

### Fake data

`USE_FAKE_NEWS` is `false` in all build types. Do not re-enable for `main`.

### Compose preview

Shared module includes `uiToolingPreview` for `@Preview` composables.

---

## Backend development tips

### Run API locally without Docker

```bash
cd backend/api
pip install -r requirements.txt
export DATABASE_URL=postgresql://news:news@localhost:5432/trusted_news
uvicorn main:app --reload --port 8000
```

(Postgres must be running — easiest via `docker compose up -d postgres`.)

### Edit RSS sources

`backend/api/ingest.py` → `FEED_SOURCES`.  
Restart API or wait for scheduled ingest.

### Edit summary logic

`backend/api/summarize.py` — weak summary detection, OG description fetch.

---

## Debugging

| Problem | Check |
|---------|-------|
| Empty feed | `curl https://api.cubicalrants.cloud/v1/feed?pageSize=5` |
| Stale articles | Pull-to-refresh; `RefreshNewsUseCase` clears unsaved rows |
| No images | API `imageUrl`; `/v1/articles/{id}/image`; Coil in `ContentNewsApplication` |
| Settings filter hiding news | Settings → category visibility |
| Emulator can’t reach API | Use `10.0.2.2:8000` for local backend |

### Logs

- **Android:** Logcat, filter `com.prod.contentnews`
- **Backend:** `docker compose logs -f api` on VPS

---

## Code review checklist

- [ ] No secrets committed
- [ ] `USE_FAKE_NEWS` remains false
- [ ] New RSS sources have correct `license` (`LicensedSummary` vs `MetadataOnly`)
- [ ] `LaunchCatalog` updated if categories change
- [ ] Unit tests pass
- [ ] Backend changes won’t break ingest on startup

---

## Related

- [08-adding-features.md](08-adding-features.md) — concrete recipes
- [05-testing.md](05-testing.md) — test commands
- [06-deployment-and-cicd.md](06-deployment-and-cicd.md) — what happens after merge
