---
name: Fresh feed product lanes
overview: Fix the three concrete app problems first (stale refresh, blurry/slow images, category-specific feeds), then outline a phased product strategy so TooBrief becomes an anti–brain-rot learning feed for exam aspirants, tech/AI readers, and curious youth—without cloning Inshorts or illegally scraping Instagram.
todos:
  - id: fix-refresh-room
    content: Replace unsaved Room feed on refresh; raise pageSize; up-to-date UX
    status: completed
  - id: fix-refresh-rank
    content: Add refresh=1 rank jitter / diversity seed on backend page 1
    status: completed
  - id: fix-images
    content: Density-aware decode, thumbnail-as-placeholder, Redis image cache, lean prefetch
    status: completed
  - id: fix-categories
    content: Server-side category fetch per chip + label mapping + denser RSS for sparse lanes
    status: completed
  - id: product-lanes-doc
    content: Document Exam / AI-Tech / Curiosity lanes + anti-brain-rot mechanics for Phase 2
    status: completed
  - id: viral-legal-design
    content: Design Reddit/YouTube API viral briefs (no IG scrape) for Phase 3
    status: completed
isProject: false
---

# Fresh feed, sharp images, real categories + product roadmap

## Why refresh feels stuck (today)

```mermaid
flowchart LR
  pull[Pull_to_refresh] --> api[Fetch_20_from_API]
  api --> room[Room_upsert_only]
  room --> ui[UI_ORDER_BY_feedRank]
  chips[Category_chip] --> filter[Client_filter_same_20]
  filter --> ui
```

- Android [`ArticleDao.syncFeedFromRemote`](trusted-news/shared/src/androidMain/kotlin/com/prod/contentnews/core/database/ArticleDao.kt) **upserts** new rows but does **not** delete unsaved old feed rows (docs say it should replace).
- Only **20** articles per refresh; ranking is **deterministic for hours**.
- Topic chips in [`FeedTopicFilter.kt`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedTopicFilter.kt) only filter the **same cached list**; the app never calls `category=` on `/v1/feed`.

**Default for this plan:** ship Phase 1 engineering now; treat viral/social and “China-style youth IQ” as Phase 2–3 product work after Phase 1 is solid.

---

## Phase 1 — Make the current app feel fresh and useful (implement next)

### 1) New news on every refresh
- In [`ArticleDao.kt`](trusted-news/shared/src/androidMain/kotlin/com/prod/contentnews/core/database/ArticleDao.kt): on refresh, **`deleteAllUnsavedArticles()`** then insert the remote page (keep saved bookmarks).
- Raise refresh `pageSize` to **50–100** in [`RoomArticleRepository`](trusted-news/shared/src/androidMain/kotlin/com/prod/contentnews/core/database/RoomArticleRepository.kt).
- Backend: add `refresh=1` on pull-to-refresh that applies light **rank jitter / diversity seed rotation** in [`ranking_service.py`](trusted-news/backend/api/ranking_service.py) / [`feed_diversity.py`](trusted-news/backend/api/feed_diversity.py) so page 1 is not identical for hours.
- UX: show **“You’re up to date”** when refresh returns 0 new IDs ([`FeedViewModel.kt`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedViewModel.kt)).

### 2) Clearer, faster images on swipe
- Prefer **full `imageUrl`** over thumbnails in [`ArticleImageUrls.kt`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/util/ArticleImageUrls.kt); use thumbnail only as Coil placeholder.
- Decode at **density-aware width** (not fixed 720) in [`HeroImageRequest.kt`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/util/HeroImageRequest.kt).
- Prefetch **next 2 cards’ primary URL only** (already partly in [`FeedScreen.kt`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt)); stop enqueueing every candidate URL.
- Backend: cache resolved bytes/URL for [`GET /v1/articles/{id}/image`](trusted-news/backend/api/main.py) in Redis so swipe is not waiting on live OG scrape ([`image_resolver.py`](trusted-news/backend/api/image_resolver.py)).

### 3) Real per-category news
- On topic change, fetch server feed with `category=` (or `/api/v1/feed/category/{name}`) from [`KtorNewsRemoteDataSource`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/core/network/KtorNewsRemoteDataSource.kt).
- Map chip labels → canonical DB categories (fix onboarding `displayName` ↔ `"AI"` / `"Tech"` mismatch in [`FeedTopicFilter.kt`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedTopicFilter.kt)).
- Expand ingest coverage for sparse lanes (exam/current affairs, layoffs, AI) via more RSS in [`ingest.py`](trusted-news/backend/api/FEED_SOURCES) so each chip has depth—not 2–3 leftovers from the same 20.

**Phase 1 success:** pull-to-refresh visibly reshuffles/replaces the stack; each chip loads distinct articles; heroes look sharp and appear by the next swipe.

---

## Phase 2 — Product positioning (not another Inshorts)

Position TooBrief as **“signal that upgrades you”** — short cards, but with purpose lanes for different ages:

| Lane | Who | What cards feel like |
|------|-----|----------------------|
| **Exam & Current Affairs** | UPSC/SSC/Board aspirants | Fact cards + “why it matters for exams” + weekly revision pack |
| **AI / LLM / Tech / Layoffs** | Builders & job seekers | Model drops, paper digests, hiring/layoff signals |
| **Curiosity / Civic IQ** | Teens & parents | Science, schemes, finance literacy — dopamine from *learning*, not gossip |

Anti–brain-rot mechanics (product, not just content):
- **Daily streak for “learned cards”** (not doomscroll minutes).
- **Explain mode**: 60–100 word brief + 3 bullet “takeaways” + optional quiz (1 question).
- **Open source still primary**; we never claim full article rights.

Do **not** chase celebrity gossip volume as the growth loop.

---

## Phase 3 — “Viral” / MSN-style dopamine (legal, planned)

**Do not scrape Instagram / LinkedIn / private social feeds** (ToS + copyright). Use allowed channels:

| Source | Approach |
|--------|----------|
| **Reddit** | Official API or RSS for selected subreddits (exam, science, India, AI) → summarize + link out |
| **YouTube** | YouTube Data API: trending/edu channels → title + chapter-style brief + embed/open |
| **X** | Only if budget for API; otherwise curated lists via RSS bridges / publisher embeds |
| **MSN-style “hit”** | Not celebrity bait: **surprise science, schemes, India wins, AI breakthroughs** ranked by freshness + cluster heat ([`cluster_service.py`](trusted-news/backend/api/cluster_service.py)) + light engagement later |

New content type later: `content_kind = news | thread | video_brief` with clear UI chrome (“From Reddit r/…” / “Video brief”) so it is not fake news.

---

## What else to cover later (backlog, not Phase 1)

- Offline “exam pack” downloads; parent mode / screen-time goals
- Hindi+English bilingual for current affairs (after English-only quality is stable)
- Creator/educator partnerships (not UGC spam)
- Weekly “IQ drop” newsletter from the same pipeline
- Play Console: ship Android build with Phase 1 fixes ([Play listing](https://play.google.com/store/apps/details?id=com.prod.contentnews))

---

## Out of scope for the immediate implementation pass

- Full Instagram/TikTok clones or unauthorized scrapers
- Rebuilding the entire app into a social network
- iOS feature parity beyond what’s already stubbed
