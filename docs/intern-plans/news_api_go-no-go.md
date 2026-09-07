---
name: News API go-no-go
overview: "Assessment of which news APIs you can use in TooBrief as a public consumer app: what you already run, what is safe only with paid/commercial terms, and what should stay discovery-only (not free republication of publisher text/images)."
todos:
  - id: verify-paid-plans
    content: Confirm commercial/paid licence status for NewsAPI.org, GNews, NewsData, Currents, Mediastack before public traffic
    status: pending
  - id: rss-primary
    content: Keep RSS as primary licensed path; treat API providers as discovery only
    status: pending
  - id: no-bulk-integrate
    content: Do not add any new news API for launch; keep existing six after paid-plan audit
    status: pending
  - id: future-newsapi-ai
    content: "If adding one API later: NewsAPI.ai (Event Registry) for story clustering/dedup only — after commercial display terms"
    status: pending
isProject: false
---

# News APIs for TooBrief — can you use them?

**Short answer:** Yes for **discovery** (headlines + link-out + short excerpts), on **paid/commercial plans** where required — **not** as a free license to republish full articles or publisher images. Your current product model (headline + ~60-word brief + open original URL) matches that pattern.

## Which API would we add?

**None right now.** You already run five headline aggregators + RSS. Another firehose (World News, Mediastack-style, Webz, NewsCatcher, Perigon) adds cost and copyright risk without fixing feed quality.

**If we add exactly one later:** [NewsAPI.ai / Event Registry](https://newsapi.ai) — for **clustering / dedup / events**, not as another raw headline pipe. That matches a real product gap (duplicate stories across providers). Skip Webz/NewsCatcher/Perigon/World News until enterprise contracts exist. Use **GDELT** only if you later want a free trends layer (signals, not article body).

You already ingest six sources today: `rss`, `newsdata`, `gnews`, `currents`, `mediastack`, `newsapi` (via `ENABLED_NEWS_PROVIDERS` in the running API).

```mermaid
flowchart LR
  providers[News APIs and RSS] --> ingest[Ingest headlines snippets URLs]
  ingest --> store[Store truncated summary image URL]
  store --> app[App shows brief and link-out]
  app --> publisher[User opens original publisher]
```

---

## Already in the app (keep, with plan checks)

| API | In code today | Production OK? | Action |
|-----|---------------|----------------|--------|
| **RSS** (licensed feeds) | Yes | Best path | Keep as primary trusted source |
| **GNews** | Yes | Paid commercial plan | Confirm commercial use; do not rely on free tier |
| **NewsAPI.org** | Yes | **Paid Business licence only** | Free Developer = testing only — must not power public Play Store traffic |
| **NewsData.io** | Yes | Paid OK for discovery | Their terms do **not** grant publisher copyright; treat text/images as unlicensed unless approved |
| **Currents** | Yes | Verify plan allows production/cache | Metadata + short snippet only |
| **Mediastack** | Yes | Verify redistribution/display terms | Headlines/discovery; get written OK before relying on images/text |

Implementation lives in backend ingest (`API_PROVIDERS` / `ENABLED_NEWS_PROVIDERS`); you store **headline, truncated summary, image URL, original URL** — not full article HTML ([docs/team/07-compliance-and-legal.md](trusted-news/docs/team/07-compliance-and-legal.md)).

---

## Not integrated yet — usable later if needed

| API | Use in TooBrief? | Notes |
|-----|-----------------|-------|
| **World News API** | Yes as discovery add-on | Same rule: extraction ≠ republication rights |
| **NewsAPI.ai / Event Registry** | Yes for clustering/dedup | Good for duplicate stories / events; negotiate display rights |
| **NewsCatcher** | Maybe (enterprise) | Ask explicitly for **consumer-app redistribution** |
| **Webz.io** | Maybe (enterprise scale) | Negotiate display, summary, image, archive rights |
| **Perigon** | Maybe for enrichment | Request explicit public mobile-feed permission |
| **GDELT** | Yes as free **signals** layer | Use for trends/events; link to publishers — do not treat as content licence |

**Do not add these until** you need more coverage/clustering and have written commercial terms. More APIs ≠ safer legally.

---

## Rules that apply to every API on this list

1. **Aggregator key ≠ copyright licence** for publisher text or photos.
2. **Safe pattern (what you do now):** headline + short summary + link to original; user reads full story on publisher site.
3. **Unsafe pattern:** scrape/store/show full articles or hotlink images without rights.
4. **NewsAPI.org free plan** is not allowed for a public app — upgrade or disable `newsapi` in `ENABLED_NEWS_PROVIDERS`.
5. Prefer **RSS with clear feed ToS** for any source you treat as “trusted / licensed summary.”

---

## Recommended stance for TooBrief

- **Add no new API for launch.**
- **Continue using** the six you already have for volume, but put **RSS first** for trust/compliance.
- **Immediately verify paid/commercial status** for NewsAPI.org, GNews, NewsData, Currents, Mediastack (keys exist; plan tier is what matters).
- **Later (only if duplicates hurt the feed):** integrate **NewsAPI.ai** behind `ENABLED_NEWS_PROVIDERS` for clustering — after written commercial/display terms. Do not add Webz / NewsCatcher / Perigon / World News in the same pass.
- Keep AI 60-word summaries as **derived briefs** with link-out — still not a substitute for publisher permission on images.

---

## If you want code changes next (after you confirm)

Only if you ask to implement:

1. Audit `.env` / provider enable list: drop any free-tier-only providers from production (especially NewsAPI.org Developer).
2. Document per-provider commercial status in [docs/team/07-compliance-and-legal.md](trusted-news/docs/team/07-compliance-and-legal.md).
3. **Do not** wire new providers in that pass unless you explicitly request NewsAPI.ai clustering.
