---
name: News18 ingest path
overview: TooBrief already runs an Inshorts-like aggregator pipeline (RSS/APIs → clean → dedupe/cluster → 60-word summary → quality gate → ranked feed). News18 is not configured today; we will add it via RSS sources plus a GNews domain fallback because News18 RSS currently returns 403 from the VPS.
todos:
  - id: restore-ingest-files
    content: Ensure ingest.py and related backend files are present from git HEAD for editing
    status: pending
  - id: add-news18-rss
    content: Add News18 English FeedSource entries + stronger RSS fetch headers
    status: pending
  - id: add-news18-gnews-fallback
    content: Add GNews domain/search fallback that normalizes publisher to News18
    status: pending
  - id: redeploy-verify
    content: Redeploy api/worker/beat, run ingest, confirm News18 articles in /v1/feed
    status: pending
isProject: false
---

# TooBrief news pipeline vs Inshorts + adding News18

## Short answer

**Yes — TooBrief already works like the aggregator model you described**, not like a newspaper that reports every story itself.

**No — News18 is not in the source list today**, so News18 cards will not appear until we add connectors.

## How TooBrief fetches news today

```mermaid
flowchart TD
  sources[RSS FEED_SOURCES + API providers]
  ingest[ingest_all_feeds]
  raw[raw_articles store]
  publish[publish_raw_articles]
  quality[quality_service auto_publish or pending_review]
  cluster[cluster_service dedupe]
  summary[summarize waterfall RSS then OG then AI]
  rank[ranking_service feed score]
  app[Android /v1/feed]

  sources --> ingest --> raw --> publish
  publish --> cluster
  publish --> summary
  publish --> quality
  quality --> rank --> app
```

| Inshorts-style step | TooBrief today | Where |
|---|---|---|
| Publisher feeds / APIs | Official RSS list (~50 sources) + NewsData/GNews/Currents/Mediastack/NewsAPI | [`backend/api/ingest.py`](trusted-news/backend/api/ingest.py) `FEED_SOURCES`, `API_PROVIDERS` |
| Article extraction / cleaning | HTML strip + text clean | `clean_news_text`, OG/image resolvers |
| Duplicate / same-event detection | URL canonicalize + headline similarity + cluster | [`dedup.py`](trusted-news/backend/api/dedup.py), [`cluster_service.py`](trusted-news/backend/api/cluster_service.py) |
| Importance / credibility | Quality score, source trust, cluster source count | [`quality_service.py`](trusted-news/backend/api/quality_service.py), [`ranking_service.py`](trusted-news/backend/api/ranking_service.py) |
| 60-word summary | RSS excerpt → same-article OG → AI (NVIDIA) last resort | [`summarize.py`](trusted-news/backend/api/summarize.py), [`ai_summary_service.py`](trusted-news/backend/api/ai_summary_service.py) |
| Editor verification | Soft gate: `auto_publish` vs `pending_review` + stale auto-approve | [`publish_service.py`](trusted-news/backend/api/publish_service.py) |
| Image + original link | RSS/OG image + `original_url` attribution | ingest + image_resolver |
| Personalized feed | Rank weights: freshness / importance / trending / personalization | [`ranking_service.py`](trusted-news/backend/api/ranking_service.py) |

Schedule (Celery beat): ingest every `INGEST_INTERVAL_MINUTES` (default 3), publish raw every 2 minutes, rankings periodically ([`celery_app.py`](trusted-news/backend/api/celery_app.py)).

Current publishers are mostly tech blogs + some India/entertainment/sports (The Hindu, Indian Express, Mint, Variety, BBC, ESPN, etc.). **No `news18` entry exists anywhere in the repo.**

## News18 blocker found on this server

From the API container (same network as ingest):

- News18 RSS endpoints return **HTTP 403** (English + Malayalam commonfeeds)
- **GNews works** and can return articles whose source/URL is News18
- NewsAPI key currently invalid (401)

So a pure “add RSS URL and hope” change will not show News18 until Cloudflare/bot block is solved or we use another path.

## Implementation plan (chosen approach)

Default: **English News18**, hybrid connector.

### 1. Restore editable backend sources if needed
Working tree is missing some tracked files that still exist in git/container (`ingest.py`, etc.). Check out those files from `HEAD` before editing so changes land in the repo, not only in the image.

### 2. Add News18 RSS sources to `FEED_SOURCES`
In [`backend/api/ingest.py`](trusted-news/backend/api/ingest.py), add `FeedSource` entries for News18 English categories (India, World, Tech, Sports, Business, Movies) using News18 `commonfeeds` / category feed URLs, with:

- `publisher_id="news18"`
- `publisher_name="News18"`
- `publisher_home_url="https://www.news18.com/"`
- `region="in"`, `language="en"`
- `license="LicensedSummary"`

Also harden RSS HTTP headers (browser-like `User-Agent` + `Accept`) in the RSS fetch path so News18 is less likely to keep returning 403.

### 3. Add a dedicated News18 GNews fallback
Because RSS is currently blocked, add a small fetch path that queries GNews for `news18.com` domain / News18-focused search and normalizes:

- `publisher_name="News18"`
- `publisher_home_url="https://www.news18.com/"`
- keep original article URL

Wire it into the existing API ingest loop (same raw → publish pipeline), rate-limit conservatively to avoid GNews 429.

### 4. Sync sources + redeploy
- `sync_sources_from_config` already upserts RSS into `sources` table
- Rebuild/restart `api` + `worker` + `beat`
- Trigger one ingest run
- Verify feed contains `publisherName: News18`

### 5. Compliance stay-the-course
Keep current policy: own 60-word factual summary, show **Source: News18**, always link `originalUrl`. Do not republish full News18 article body. Prefer publisher/OG image only when already permitted by current resolver rules.

## What you will see after this

- News18 stories appear in the app feed with News18 attribution
- Same clustering/summary/ranking path as other publishers
- If News18 later opens RSS or a licensed partner feed, RSS becomes primary and GNews fallback can stay as backup

## Out of scope for this change

- Full human editorial desk workflow
- Paid News18 partnership negotiation (recommended later for reliable licensed volume)
- Fixing the invalid NewsAPI key (optional separate task)
