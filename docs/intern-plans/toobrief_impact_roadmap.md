---
name: TooBrief Impact Roadmap
overview: "A product + engineering roadmap to differentiate TooBrief from Inshorts: fix freshness/images/category feeds first, then build an India-youth “Mind Fuel” product (AI + current affairs + curated viral), with clear ROI and anti–brain-rot positioning."
todos:
  - id: phase0-fresh-feed
    content: Replace-on-refresh + hub-specific /v1/feed + new-story count UX
    status: completed
  - id: phase0-images
    content: Device-pixel Coil sizing, 3-page prefetch, proxy WebP resize
    status: completed
  - id: phase0-hub-sources
    content: Non-overlapping hubs + RSS packs for AI, CA/exam, careers
    status: completed
  - id: phase1-signal-deck
    content: "Depth layer: Why it matters / Exam angle / How to try"
    status: completed
  - id: phase2-curated-viral
    content: YouTube+Reddit curated briefs (no Insta clone); MSN-style topic mosaic
    status: completed
  - id: phase3-growth-roi
    content: Share templates, coaching digests, ads/affiliates after retention
    status: completed
isProject: false
---

# TooBrief: World-class differentiation & impact roadmap

## Product thesis (what Inshorts is not)

Inshorts = **generic short news for everyone**. TooBrief should be:

**Mind Fuel for India** — a daily intellectual habit that replaces doomscroll with *skill-building dopamine*: AI/LLM, careers/layoffs, competitive-exam current affairs, and *curated* viral (not raw Reels).

| Inshorts | TooBrief wedge |
|----------|----------------|
| One mixed feed | **Mission hubs** with separate content pipelines |
| Headline + 60 words | **Dual layer**: 60-word brief + “Why it matters / How to try / Exam angle” |
| Passive scrolling | **Signal Deck**: swipe for depth, save learning cards, weekly IQ streak |
| Publisher RSS only | RSS + **curated viral briefs** (summarized, attributed, no Reels clone) |
| Entertainment dopamine | **Constructive dopamine**: mastery, status via streaks/knowledge, not likes |

**Default 90-day wedge (chosen):** **AI + Careers + Current Affairs** for 16–30 India youth (exam + tech). Full “China youth IQ” vision stays the north star; social-viral is **Phase 2 curated**, not Phase 1 clone of Instagram.

---

## Why refresh feels “same news” (today)

```mermaid
flowchart LR
  Pull[Pull to refresh] --> Page1[Fetch only page 1 ~20]
  Page1 --> Merge[Room merge upsert]
  Merge --> Keep[Pager keeps same story]
  Keep --> SameFeel[User sees same cards]
```

Root causes in code:
- Merge-only cache in [`RoomArticleRepository.kt`](shared/src/androidMain/kotlin/com/prod/contentnews/core/database/RoomArticleRepository.kt) — does not replace feed
- Client filter only in [`FeedTopicFilter.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedTopicFilter.kt) — hubs share one corpus
- Images: fixed **720px** decode + proxy-first cold path in [`ArticleImageUrls.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/util/ArticleImageUrls.kt) / [`HeroImageRequest.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/util/HeroImageRequest.kt)

---

## Phase 0 — Trust the product (2–3 weeks) — MUST SHIP FIRST

Without this, no viral loops or brand story will stick.

### 0A. Fresh news every refresh
- On pull-to-refresh: **replace** unsaved feed window (keep bookmarks), not only merge
- Pass hub/`category` to `/v1/feed` (API already supports it in [`main.py`](backend/api/main.py)); stop client-only filtering of one blob
- Add `since` / “stories newer than last open” + toast: “N new” vs “You’re up to date”
- Increase ingest cadence for priority sources; bust server Redis cache on personalized refresh
- After pull-to-refresh: scroll to newest (already partly wired via `scrollToTop`)

### 0B. Clear, fast images
- Coil size = **device pixel width** (density × screen), not hard-coded 720
- Prefetch **next 3 pages** with same URL list as display (`heroImageCandidatesWithRelated`)
- Prefer cached direct URL when proxy cold; never show unrelated borrowed image as primary (category pool only after fail)
- Backend: return resized WebP when `w=` is set (proxy currently ignores resize)

### 0C. Real category-specific news
- Split hubs into **non-overlapping** primary categories + tag rules in [`FeedHub.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/core/model/FeedHub.kt)
- Server-side feed per hub; add missing RSS for empty hubs (Education, How-to-AI, India CA)
- Add sources: PIB / PRS / The Hindu Education / exam CA digests; more layoff/jobs feeds

**Success metrics:** ≥40% refreshes show ≥1 new ID; image paint &lt;400ms on swipe for prefetched cards; hub Jaccard overlap &lt;0.3.

---

## Phase 1 — Differentiation (product, 4–8 weeks)

### Core experience: Signal Deck (not Inshorts card)
- Front: 60-word brief + image/video
- Depth swipe: **Why it matters** / **Exam / Career angle** / **Try this** (tool or concept)
- End of day: **5-minute Mind Fuel** recap (AI + CA + 1 career)

### Audience lanes (one app, three modes — not three apps)
1. **Tech / LLM** — models, tools, layoffs, how-to-try
2. **Exam / Current affairs** — daily CA cards, revision packs, “UPSC angle”
3. **Everyone** — India + world explainers, plain language

### Anti–brain-rot design (China youth inspiration, India ethics)
- **Streaks for learning**, not infinite scroll bait
- Daily time budget (e.g. 12 min “fuel done”)
- No infinite Reels; viral items become **text+source briefs**
- Parent/teacher share packs (schools/coaching)

---

## Phase 2 — “Viral like MSN / social” — planned correctly

**Do not** scrape Instagram/Reels illegally or become another short-video app (legal risk + brain-rot contradiction).

### Allowed architecture

```mermaid
flowchart TB
  Sources[Official APIs and RSS and YouTube channels]
  Curator[Human or LLM curator]
  Brief[60-word attributed brief]
  Deck[Feed card with Open original]
  Sources --> Curator --> Brief --> Deck
```

| Platform | Plan |
|----------|------|
| YouTube | Channel RSS / Data API → explainer clips + summary card (already have YT embed path) |
| X / LinkedIn | Only via **publisher RSS** or official embeds / partner APIs; show as “Trending take” brief |
| Reddit | Official API, subreddits (r/MachineLearning, IndiaSpeaks CA) → top posts as **discussion briefs** |
| Instagram | **Skip native ingest** initially; link-out only when publisher posts OG |
| MSN-style dopamine | **Topic mosaic**: Breaking / Explained / Careers / Exam / AI Tool — not random celebrity churn |

**Dopamine hit (ethical):** novelty + clarity + mastery (“I learned something”) + social proof (“3 sources agree”) — not infinite lust/rage.

---

## Phase 3 — Growth, ROI, “everyone downloads”

### Why people install (jobs-to-be-done)
- Student: “Finish CA without YouTube rabbit holes”
- Techie: “Know LLM news before standup”
- Parent: “Kid scrolls something useful”
- Job seeker: “Layoffs + hiring signals”

### Growth loops
1. **Share card** (already shipping) with exam/AI angle quote
2. Coaching institutes / colleges: daily CA PDF from TooBrief
3. WhatsApp channel / Telegram digest
4. SEO site [`docs/website`](docs/website) + Play Store ASO (already started)

### ROI model (honest)
| Stream | Timing | Notes |
|--------|--------|-------|
| Ads (feed native) | Month 2–3 | After retention exists |
| Affiliate (AI tools, courses) | Month 3+ | Fits “How to try” |
| B2B coaching white-label digests | Month 4+ | Highest India fit |
| Premium later | After 90 days free | Streaks, offline packs, no ads |

**Unit economics focus:** D1/D7 retention and “stories finished” &gt; downloads vanity.

---

## What NOT to build (keeps you different)

- Full Instagram/TikTok clone
- Unattributed scraped social dumps
- 40 hubs with empty feeds
- Paywall before habit forms
- Ragebait “dopamine” celebrity carousel as core

---

## Implementation priority (engineering order)

1. Fresh feed replace + hub server fetch + new-count UX  
2. Image density + prefetch + proxy resize  
3. Hub source packs (AI / CA / Careers) in [`ingest.py`](backend/api/ingest.py)  
4. Signal Deck depth layer  
5. Curated YouTube + Reddit briefs  
6. Streaks / daily Mind Fuel / share templates  

---

## Impact north star

**“Replace 20 minutes of brain-rot with 8 minutes of Mind Fuel.”**  
Measure: weekly active learners, CA packs completed, AI “try this” taps, share rate — not raw DAU alone.
