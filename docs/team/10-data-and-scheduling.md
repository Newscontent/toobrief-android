# 10 — Data Storage & Scheduling

How fresh news reaches users, where data lives, and how to tune it.

---

## Overview

```mermaid
sequenceDiagram
    participant RSS as Publisher RSS
    participant Ingest as ingest.py (scheduler)
    participant PG as PostgreSQL
    participant API as FastAPI
    participant App as Android app
    participant Room as Room SQLite

    Note over Ingest: Every 10 min (default)
    RSS->>Ingest: Fetch ~24 feeds
    Ingest->>PG: Upsert articles, prune old

    App->>API: GET /v1/feed
    API->>PG: Query last 30 days
    API->>App: JSON articles
    App->>Room: Replace unsaved cache
```

---

## Server scheduler (not Linux cron)

The API runs **APScheduler** inside the Docker container — no separate `crontab` on the VPS.

| Event | When | Code |
|-------|------|------|
| First ingest | API container start | `main.py` → `startup()` |
| Repeat ingest | Every **10 minutes** (default) | `INGEST_INTERVAL_MINUTES` |
| What runs | `ingest_all_feeds()` | `backend/api/ingest.py` |

### Configure on VPS

Edit `backend/.env`:

```env
INGEST_INTERVAL_MINUTES=10
```

Apply:

```bash
cd /opt/trusted-news/backend
docker compose up -d api
```

| Value | Use case |
|-------|----------|
| `10` | **Default** — good balance for tech news |
| `5` | More aggressive; watch VPS CPU and publisher rate limits |
| `15–30` | Lower server load |
| `1` | ❌ Not recommended — RSS feeds rarely update every minute |

After changing `.env`, restart the API container. GitHub auto-deploy does **not** overwrite `.env` on the VPS.

---

## What each ingest cycle does

1. Fetch up to 30 entries per RSS source (~24 sources)
2. Deduplicate by normalized headline
3. Trim summaries to **60 words**; enrich weak text from Open Graph
4. Fetch hero images (budget per cycle)
5. Upsert into PostgreSQL `articles` table
6. **Prune** articles older than **45 days**

---

## Server storage (PostgreSQL)

| Item | Detail |
|------|--------|
| **Database** | `trusted_news` |
| **Table** | `articles` |
| **Docker volume** | `postgres_data` (persists across container restarts) |
| **Schema** | `backend/api/models.py` → `ArticleRow` |

### Retention rules

| Rule | Where | Value |
|------|-------|-------|
| Prune on ingest | `ingest.py` → `_prune_stale_articles` | Delete rows **> 45 days** old |
| API feed filter | `main.py` → `get_feed` | Return only **last 30 days** |
| User data on server | `POST /v1/sync` | V1 stub — **not stored** yet |

### Inspect data on VPS

```bash
docker compose exec postgres psql -U news -d trusted_news -c "SELECT COUNT(*) FROM articles;"
docker compose exec postgres psql -U news -d trusted_news -c "SELECT headline, publisher_name FROM articles ORDER BY published_at_epoch_millis DESC LIMIT 5;"
```

---

## Android storage

| Store | Technology | Path / name | Contents |
|-------|------------|-------------|----------|
| Article cache | Room SQLite | `trusted-news.db` on device | Headlines, summaries, images URLs, saved/read |
| User preferences | DataStore | app private storage | Hidden categories, blocked publishers/keywords |

### Feed cache behavior (`RoomArticleRepository.refresh`)

1. Call `GET /v1/feed?pageSize=100`
2. Delete **unsaved** articles older than 30 days
3. Delete **all unsaved** feed articles
4. Insert fresh list from API
5. Preserve `isSaved` and `isRead` for matching IDs

**UI feed:** shows newest **100** articles (`ArticleDao.feedArticles` LIMIT 100).

### When the app fetches new data

| Trigger | Interval | File |
|---------|----------|------|
| App first launch | Once | `AppContainer.initialize()` |
| Open feed (stale) | If last refresh **> 5 min** | `FeedViewModel.refreshIfStale()` |
| Pull to refresh | User action | `FeedScreen` |
| Background | Every **2 hours** | `NewsSyncScheduler.kt` (WorkManager) |

WorkManager requires network + battery/storage not low.

### Worst-case delay for a new story

```
Publisher posts → up to 10 min (ingest) → user opens app or background sync → appears in feed
```

User can always **pull to refresh** for immediate API fetch.

---

## Tuning cheat sheet

| Goal | Change |
|------|--------|
| Fresher server data | Lower `INGEST_INTERVAL_MINUTES` on VPS |
| Fresher app without user action | Already 2 h WorkManager; minimum practical ~15 min |
| Less VPS load | Raise ingest interval to 15–30 |
| More articles on device | Increase `LIMIT 100` in `ArticleDao.kt` (impacts memory) |

---

## V2 plan — Push notifications (breaking news)

**Status:** Not implemented in V1. Roadmap for a real-world “instant” feel.

### Architecture (proposed)

```mermaid
flowchart LR
    Ingest[ingest.py] -->|new article ids| Notify[notification service]
    Notify --> FCM[Firebase Cloud Messaging]
    FCM --> Device[Android app]
    Device --> Tap[Open article in app]
```

### Implementation steps

| Phase | Task | Owner |
|-------|------|-------|
| 1 | Firebase project + `google-services.json` (already optional for Crashlytics) | Android |
| 2 | Add FCM dependency + `FirebaseMessagingService` in `androidApp` | Android |
| 3 | Store device FCM tokens in PostgreSQL (`device_tokens` table) | Backend |
| 4 | `POST /v1/devices/register` endpoint | Backend |
| 5 | After ingest, if `new_article_count > 0`, send batched FCM data message | Backend |
| 6 | User settings: “Breaking news alerts” toggle (DataStore + sync) | Android |
| 7 | Play Console — declare notifications permission (Android 13+) | Product |

### Design decisions for V2

| Topic | Recommendation |
|-------|----------------|
| **Frequency** | Max 1 notification per ingest cycle; batch “3 new stories” not per-article spam |
| **Categories** | Respect hidden categories from preferences |
| **Quiet hours** | Optional 22:00–08:00 local time |
| **MetadataOnly** | Include HN headlines in alerts or exclude — product choice |
| **Cost** | FCM free tier sufficient for early users |

### Files to create (V2)

```
backend/api/notifications.py
backend/api/models.py          # DeviceToken row
androidApp/.../TrustedNewsMessagingService.kt
shared/.../feature/settings/   # alert toggle
```

### Until V2 ships

- **10 min ingest** + **2 h background sync** + **pull-to-refresh** is the production pattern.
- Set expectations in Play Store listing: “Updated frequently from trusted RSS sources.”

---

## Related

- [02-architecture.md](02-architecture.md)
- [06-deployment-and-cicd.md](06-deployment-and-cicd.md)
- [CHEATSHEET.md](CHEATSHEET.md)
