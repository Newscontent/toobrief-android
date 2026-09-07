---
name: Unique feed swipe
overview: "Replace the Inshorts-style full-page vertical cards with an TooBrief “Signal Deck”: peek of the next story, depth transforms while swiping, and an editorial card layout so the feed no longer feels copied."
todos: []
isProject: false
---

# Unique Signal Deck feed swipe

## Problem
The feed in [`FeedScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt) mirrors Inshorts: `VerticalPager` + `InshortsArticleCard` with image-on-top / text-below / dark “Tap to read more” bar.

## Direction (locked)
Build a **Signal Deck** — still vertical one-story-at-a-time (keeps existing ViewModel/pagination), but visually and motion-wise distinct:

```mermaid
flowchart TB
  topicStrip[Topic strip]
  pager[VerticalPager with peek padding]
  current[Active card: cinematic hero + glass brief]
  nextPeek[Next card scaled and peeking below]
  topicStrip --> pager
  pager --> current
  pager --> nextPeek
```

## Interaction / motion
- Keep `VerticalPager` (same load-more, prefetch, analytics hooks).
- Add vertical `contentPadding` so ~12–18% of the next card peeks.
- Per-page `graphicsLayer` from page offset:
  - outgoing: slight scale down + fade + soft Y parallax
  - incoming: scale up into focus
- Slight Z elevation / shadow on the focused card only.
- No new swipe-to-save gestures (keep bookmark/share taps).

## Card layout (anti-Inshorts)
Rename and redesign `InshortsArticleCard` → `SignalDeckCard`:

| Was (Inshorts-like) | Becomes (TooBrief) |
|---|---|
| Split 50/50 image then text | Full-bleed cinematic hero (~65%) |
| Headline only under image | Headline + publisher chip over hero with bottom gradient |
| Flat body block | Frosted “brief sheet” over/under hero edge |
| Full-width teal “Tap to read more” bar | Compact pill CTA (“Open original”) |
| Save/Share on image bottom strip | Floating action cluster (top-end) |

Keep hero video path via existing `ArticleHeroMedia` / `isActive`.

## Files to change
- Primary: [`shared/.../feature/feed/FeedScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt)
  - Transform pager page modifiers
  - Replace `InshortsArticleCard`, `TapToReadBar`, hero action strip layout
- Light touch only if needed: [`Color.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/ui/theme/Color.kt) for one deck surface/glass tint
- Do **not** change `FeedViewModel`, open-article flow, or search/saved list UIs

## Out of scope
- Horizontal swipes, story stacks like Snapchat, or rewriting backend feed APIs
- Android 12 system splash / Play listing assets

## Done when
- Cold feed no longer reads as image/text/Tap-to-read Inshorts clone
- Swipe up shows depth + next-card peek
- Save, share, open original, video autoplay, pagination still work
