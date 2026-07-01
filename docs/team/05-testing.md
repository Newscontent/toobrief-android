# 05 — Testing

## Automated tests

### Shared module unit tests (required before every PR)

```bash
./gradlew :shared:testAndroidHostTest
```

Location: `shared/src/commonTest/kotlin/`

Current coverage example: `SearchArticlesUseCaseTest` — blocked keywords excluded from search.

### Android lint

```bash
./gradlew :androidApp:lintDebug
```

Report: `androidApp/build/reports/lint-results-debug.html`

### Full CI parity (what GitHub Actions runs)

```bash
./gradlew :shared:testAndroidHostTest --stacktrace
./gradlew :androidApp:assembleDebug --stacktrace
./gradlew :androidApp:lintDebug --stacktrace
```

---

## Manual QA checklist (Android)

Run on a **physical device** and **emulator** before release.

### Feed

- [ ] App launches; feed loads within ~10 s on good network
- [ ] Pull-to-refresh shows banner (“X new stories” or “You’re up to date”)
- [ ] Swipe up through stories; last page shows “You’re all caught up”
- [ ] Licensed articles show ≤60-word summary
- [ ] Hacker News items show headline only (no junk “Points:” text)
- [ ] Hero images load for TechCrunch / BBC-style posts (or publisher placeholder)
- [ ] Tap “Tap to know more” opens article detail

### Article detail

- [ ] Headline, trust panel, summary (if licensed)
- [ ] “Open original source” opens browser
- [ ] Save / unsave works

### Search

- [ ] Search returns relevant results
- [ ] Blocked keywords in Settings exclude matches

### Saved

- [ ] Saved articles persist after app restart
- [ ] Saved articles survive feed refresh

### Settings

- [ ] Hide category removes articles from feed
- [ ] Privacy / Terms links open `cubicalrants.cloud`
- [ ] Block publisher ID works (e.g. `hackernews`)

### Offline

- [ ] Open app in airplane mode after one successful sync — cached feed visible

### Rotation

- [ ] Rotate device on feed — no crash, state preserved

---

## Backend smoke tests

```bash
# Health
curl -fsS https://api.cubicalrants.cloud/health

# Feed shape
curl -fsS "https://api.cubicalrants.cloud/v1/feed?pageSize=3" | jq .

# Search
curl -fsS "https://api.cubicalrants.cloud/v1/search?q=android&pageSize=5"

# Image proxy (use a real article id from feed)
curl -I "https://api.cubicalrants.cloud/v1/articles/ARTICLE_ID/image"
```

On VPS after deploy:

```bash
ssh root@76.13.25.110
cd /opt/trusted-news/backend   # adjust path if nested
docker compose ps
docker compose logs api --tail 50
```

---

## Release build test (maintainer only)

```bash
# Local (needs keystore.properties)
./gradlew :androidApp:bundleRelease

# CI: tag a version
git tag v1.0.1
git push origin v1.0.1
# Download AAB from GitHub Actions artifacts
```

Install release APK/AAB on device; verify ProGuard didn’t break networking or Room.

---

## Regression areas (high risk)

| Area | Files |
|------|-------|
| Feed refresh / stale data | `RoomArticleRepository`, `ArticleDao.syncFeedFromRemote` |
| Summary display | `ArticleSummaryDisplay.kt`, `summarize.py` |
| Images | `summarize.py`, `ingest.py`, `ContentNewsApplication`, `ArticleImageUrls.kt` |
| Preferences filtering | `NewsUseCases.kt`, `DataStoreUserPreferencesRepository` |

---

## Related

- [04-development-workflow.md](04-development-workflow.md)
- [06-deployment-and-cicd.md](06-deployment-and-cicd.md)
