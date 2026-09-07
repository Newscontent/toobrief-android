---
name: Inshorts feature gap
overview: TooBrief does not have everything Inshorts lists. You already cover the core short-news loop; several Inshorts marketing features are missing or only partial.
todos:
  - id: share-sheet
    content: Replace share-open-URL with Android system share sheet
    status: pending
  - id: hindi-ui
    content: Localize AppStrings for Hindi UI
    status: pending
  - id: push-daily
    content: Ship capped daily/breaking FCM notifications
    status: pending
  - id: widget
    content: Add home-screen headlines widget
    status: pending
isProject: false
---

# TooBrief vs Inshorts — do we have it all?

**Short answer: No.** You have the core Inshorts-like experience (~70-word cards, vertical swipe, categories/hubs, open original, search, offline, videos). You do **not** match Inshorts on Hindi content, home widget, proper share sheet, daily breaking-news push, and broad India current-affairs positioning.

## Already in TooBrief (HAS)

| Inshorts claim | TooBrief |
|---|---|
| Short crisp summaries | Yes — ~70-word briefs ([`Formatting.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/util/Formatting.kt), backend summarize) |
| Multi-source headlines | Yes — RSS from many publishers ([`ingest.py`](backend/api/ingest.py)) |
| Vertical short reader + open original | Yes — [`FeedScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt) |
| Categories / personalized topics | Yes — hubs + favorites ([`FeedHub.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/core/model/FeedHub.kt)) |
| Search | Yes — keyword search ([`SearchScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/search/SearchScreen.kt)) |
| Offline / cached images | Yes — Room + Coil disk cache |
| Videos | Yes — Videos hub + players |
| Privacy-light permissions | Yes — INTERNET / network / notifications only (no storage permission like Inshorts lists) |

## Partial (looks similar, not full Inshorts)

| Inshorts claim | Gap |
|---|---|
| English **or Hindi** | Language picker exists; **UI + RSS content stay English** |
| My Feed learns as you swipe | Ranking uses views/bookmarks; **no like/dislike swipe learning** |
| Related search suggestions | Search works; **no smart related-topic bot** |
| Daily limited notifications | FCM wired; **not a polished daily/breaking product with caps** |
| Share to WhatsApp / social | Share opens source URL; **no Android share sheet** |
| National current affairs breadth | Tech/AI-first; sports/Bollywood/finance exist but **not Inshorts-level India/politics/world** |

## Missing

| Inshorts claim | Status |
|---|---|
| Home screen widget | **Missing** |
| UPSC / exam positioning | **Not a product goal for TooBrief** (and you shouldn’t copy that claim) |
| “Best of 2015 / press quotes” style marketing | Listing copy only — write your own TooBrief story |

## Positioning difference (important)

Inshorts = **general India current affairs** in 60 words.  
TooBrief = **tech/AI briefs** (now with hubs for everyone + builders).

You should **not** claim “all Inshorts features” or UPSC prep on Play Store. Claim what you actually ship.

## If you want closer parity next (priority order)

1. **System share sheet** (WhatsApp/etc.) on share button  
2. **Real Hindi UI strings** (then Hindi sources if you add them)  
3. **Working daily/breaking notifications** with a daily cap  
4. **Home screen widget** (headlines)  
5. Broader India/politics hubs only if you want to leave the AI niche

No code changes in this step — this is the gap map for Play Store honesty and next build priorities.
