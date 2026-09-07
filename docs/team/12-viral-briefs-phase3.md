# Viral / social briefs — Phase 3 (legal design)

Goal: MSN-style “dopamine hit” discovery **without** cloning Instagram or scraping private social feeds.

## Hard rules

- **Do not scrape** Instagram, LinkedIn, TikTok, or private X timelines (ToS + copyright).
- Always **link out** to the origin; TooBrief shows a brief, not the full post HTML.
- New content kinds must be labeled in UI: `news` | `thread` | `video_brief`.

## Allowed channels

| Source | Approach | Notes |
|--------|----------|-------|
| **Reddit** | Official API or public RSS for curated subreddits (r/UPSC, r/india, r/MachineLearning, r/science) | Summarize title + top comment context; open Reddit URL |
| **YouTube** | YouTube Data API (edu / news / AI channels) | Title + chapter-style brief + embed or open YouTube |
| **X** | Paid API only if budget exists; otherwise skip or use publisher RSS that already embeds tweets | No unofficial scrapers |
| **MSN-style heat** | Rank by freshness + cluster heat ([`cluster_service.py`](../backend/api/cluster_service.py)) + later light engagement | Prefer science, schemes, India wins, AI breakthroughs — not celebrity bait |

## Content model (future)

```text
content_kind: news | thread | video_brief
platform_origin: reddit | youtube | rss | news_api
origin_url: https://...
engagement_hint: optional float (never invent fake virality)
```

UI chrome examples:

- “From Reddit · r/MachineLearning”
- “Video brief · YouTube”

## Ranking for “hit” without brain rot

1. Cluster heat (multi-publisher confirmation) already exists.
2. Add optional engagement from *our* app events (views/shares), not scraped likes.
3. Downrank gossip / crime / ragebait categories (already partly in ranking sensitive list).

## Rollout order

1. Reddit RSS/API for 5–8 educational subreddits → `thread` briefs.
2. YouTube Data API for a curated channel list → `video_brief`.
3. Heat ranking polish using cluster + in-app engagement.
4. Only then consider paid X API.

## Explicitly out of scope

- Instagram Reels / Stories ingest
- LinkedIn post scraping
- Fake “viral score” pulled from third-party dashboards without licenses
