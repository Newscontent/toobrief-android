# 08 — Adding Features (Recipes)

Step-by-step guides for common changes.

---

## Recipe A — Add a new RSS news source

**Owner:** Backend dev  
**Files:** `backend/api/ingest.py`, optionally `LaunchCatalog.kt`

### 1. Add feed to `FEED_SOURCES`

```python
FeedSource(
    url="https://example.com/feed.xml",
    publisher_id="example-blog",           # unique slug
    publisher_name="Example Blog",
    publisher_home_url="https://example.com/",
    category="Technology",                 # must match enum string in API
    license="RssTeaser",                   # or "MetadataOnly" — never claim Licensed without a contract
),
```

### 2. Update category picker (if new category)

`shared/src/commonMain/kotlin/com/prod/contentnews/core/model/LaunchCatalog.kt`:

```kotlin
NewsCategory.YourNewCategory,
```

If the category doesn’t exist, add it to `NewsModels.kt` → `NewsCategory` enum.

### 3. Test locally

```bash
cd toobrief-backend   # separate clone — RSS sources live there
docker compose up -d postgres api
docker compose logs -f api   # watch ingest on startup
curl "http://127.0.0.1:8000/v1/feed?pageSize=5"
```

### 4. Compliance

See [07-compliance-and-legal.md](07-compliance-and-legal.md) checklist.

### 5. Ship

```bash
git checkout -b feature/add-example-blog-feed
git commit -m "Add Example Blog RSS feed."
git push -u origin feature/add-example-blog-feed
# PR on toobrief-backend → merge → deploy via that repo's workflow
```

---

## Recipe B — Add a new app screen

**Owner:** Android/KMP dev

### 1. Create feature package

```
shared/src/commonMain/kotlin/com/prod/contentnews/feature/myfeature/
├── MyFeatureScreen.kt
└── MyFeatureViewModel.kt
```

### 2. Add use case (if needed)

`shared/.../core/domain/NewsUseCases.kt` + repository method.

### 3. Wire navigation

`shared/.../ContentApp.kt` — add route to `NavHost` / bottom bar.

### 4. Expose dependency

`AppDependencies.kt` + `AndroidAppDependencies.kt` — add use case to graph.

### 5. Test

```bash
./gradlew :shared:testAndroidHostTest
./gradlew :androidApp:assembleDebug
```

---

## Recipe C — Add a new API field (end-to-end)

Example: add `authorName` to articles.

| Step | File |
|------|------|
| 1. DB column | `backend/api/models.py` |
| 2. Ingest mapping | `backend/api/ingest.py` |
| 3. API DTO | `backend/api/main.py` → `ArticleDto` |
| 4. Kotlin DTO | `shared/.../NewsApiContract.kt` |
| 5. Domain model | `shared/.../NewsModels.kt` |
| 6. Mapper | `shared/.../NewsMappers.kt` |
| 7. Room entity | `shared/.../ArticleEntity.kt` + migration if needed |
| 8. UI | Feed/article screens |

**Room migrations:** current DB version may need bump + migration in `ContentDatabase.kt` — coordinate with team lead.

---

## Recipe D — Change API base URL (staging)

**Temporary local only** — do not merge to `main`:

`androidApp/build.gradle.kts`:
```kotlin
buildConfigField("String", "NEWS_API_BASE_URL", "\"http://10.0.2.2:8000\"")
```

Production value: `https://api.toobrief.com`

---

## Recipe E — Improve summaries for a publisher

**Owner:** Backend dev  
**File:** `backend/api/summarize.py`

- `is_weak_summary()` — detection rules
- `fetch_og_description()` — page metadata
- `enrich_licensed_summary()` — orchestration

Ingest calls enrichment in `ingest.py` with `SUMMARY_ENRICH_BUDGET` per cycle.

---

## Recipe F — Block a publisher in Settings (user-facing)

Already implemented — users enter `publisher_id` (e.g. `hackernews`).

To change defaults or add hard-coded blocks: `DataStoreUserPreferencesRepository` + `ObserveTrustedFeedUseCase` filter logic in `NewsUseCases.kt`.

---

## Recipe G — Play Store release

1. Bump `versionCode` / `versionName` in `androidApp/build.gradle.kts`
2. `git tag v1.x.x && git push origin v1.x.x`
3. Download AAB from GitHub Actions
4. Play Console → Production → Create release

---

## Anti-patterns (don’t do this)

| Don’t | Why |
|-------|-----|
| Enable `USE_FAKE_NEWS` on `main` | Users see stale fake articles |
| Commit `.env`, keystore, `google-services.json` | Security incident |
| Scrape full articles into DB | Copyright violation |
| Add AI summarization without legal review | Cost + compliance |
| Skip `LaunchCatalog` when adding categories | Settings UI out of sync |

---

## Related

- [04-development-workflow.md](04-development-workflow.md)
- [05-testing.md](05-testing.md)
- [03-repository-map.md](03-repository-map.md)
