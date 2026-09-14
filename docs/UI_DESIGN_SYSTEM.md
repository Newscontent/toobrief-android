# TooBrief Spark UI Design

## Direction

TooBrief is a **learning brief reader** with constructive dopamine: calm reading
baseline, sharp reward spikes on mastery (learned, streak, ritual complete)—not
doomscroll chrome. The visual language is **Spark**: Ocean Ink brand spine for
chrome (calm, premium) with the red **TOB** mark reserved for launcher/splash,
and Spark Citron for win moments only.

One story per viewport. Photography carries most of the color. The interface
helps readers understand the news without competing with it.

The app uses a shared Compose interface for Android and iOS. Native media,
sharing, authentication, and platform integrations remain in their existing
platform modules. Existing API and storage identifiers remain compatible.

## India Edition

India is the app's only selectable edition. The feed has no country picker,
and reading settings show India without a selection control. Onboarding starts
with language selection, followed by interests and an optional Indian city.

Supported languages: English, Hindi, Marathi, Tamil, Telugu, Bengali, Kannada,
Malayalam, Gujarati, Punjabi, Odia, Assamese, and Urdu. Existing Indian state
and city selection remains available in feed preferences.

## Psychology (why Spark looks this way)

- **Processing fluency** — mist canvas, high-contrast ink, photo-led cards.
- **Cognitive load** — one brief per screen; clear head → body → meta hierarchy.
- **Peak–end** — invest motion in card settle, Brief Spark (learned), Charge Complete.
- **Goal-gradient** — Mind Fuel ember progress eases faster near n/10.
- **Habit loop** — hub/Mind Fuel cue → swipe routine → spark/streak reward.
- **Ethical variable reward** — novelty from stories + occasional sparks; no
  likes, heat rings, FOMO timers, or gambling loops.

## Visual Rules — Spark tokens

| Token | Light | Dark | Role |
| --- | --- | --- | --- |
| Canvas mist | `#EEF1F6` | `#0C0E12` | Calm baseline |
| Card porcelain | `#FFFFFF` | `#171A21` | Story surface |
| Ink | `#12151C` | `#F2F4F7` | Primary text |
| Muted | `#5C6570` | `#A0A8B4` | Meta / secondary |
| Ocean Ink | `#0B6E99` | `#5EC4E8` | Primary / selection / CTAs |
| Soft Ocean | `#E0F2FA` | `#0F3040` | Selected fills |
| Spark Citron | `#C6F135` | `#A8C92E` | Learned / streak / ritual wins only |
| TOB mark | `#E30613` | — | Launcher / splash tile only |
| Danger | `#B42318` | `#F97066` | Errors only — never CTAs |

- Use MaterialTheme semantic colors in screen code. Define palette values in
  the shared theme (`Color.kt` / `Theme.kt`), not per category or per screen.
- Pair every colored surface with its semantic foreground.
- Use bold Manrope for feed headlines, Manrope for summaries and controls,
  and Newsreader for article-reader editorial headlines.
  Retain system fallback fonts for non-Latin languages and respect text scaling.
- Keep body tracking near zero. Do not vary font size with viewport width.
- Use **12 dp** story corners, **10 dp** chips, edge-to-edge feed media,
  **18 dp** reading insets, and **~2 dp** soft card elevation.
- Use 48 dp minimum action targets.
- Do not wrap whole settings sections in decorative cards. Use rows, whitespace,
  and dividers; cards are for individual stories and repeated items.
- Prefer reduce-motion: skip Brief Spark / Save Pulse bursts; keep color state.

## Reading Card (Spark brief)

1. Story photo or native video.
2. Publisher chrome with Follow + listen/bookmark/share; learned check may Brief Spark.
3. Bold sans-serif headline, up to three lines (~20 sp); full headline in the article.
4. Brief summary (~15 sp, darker ink), capped at 65 words.
5. Related briefs strip when available.
6. Category chip + attribution footer.

Image and video stories share the same layout. The vertical pager snaps at most
one page per fling, preserves page keys, and retains image prefetching and
reading-position behavior.

Hero uses landscape-friendly aspect (~3:2), capped by remaining text chrome.
News photos use aspect-ratio-preserving Fit, not Crop, centered on a neutral
surface.

Mind Fuel reading reserves space below the pager for Ember Progress controls.

## Dopamine moments (UI-only)

1. **Brief Spark** — citron micro-burst on mark-learned (~180–280 ms).
2. **Magnetic hub snap** — Ocean Ink underline + spring settle on topic change.
3. **Ember Progress** — thin progress under Mind Fuel chrome; accelerates near goal.
4. **Charge Complete** — “Mind charged” peak card + share CTA.
5. **Save Pulse** — bookmark fill + single expanding ring.
6. **Startup Ignition** — TOB tile charges; Charge/Citron progress.

## Screen Plan

| Screen | Spark treatment |
| --- | --- |
| Feed | Mist canvas, Spark brief card, magnetic hub strip |
| Video feed | Same card with native video |
| Discover | Magazine mosaic; one hero spark card |
| Saved | Editorial list; motivating empty state |
| Article | Newsreader heads; calm chrome; Charge actions |
| Profile | Competence showcase (streak) + row settings |
| Mind Fuel | Ember progress, citron milestones, Charge Complete |
| Onboarding | Step theatre; Charge CTAs; soft select fills |
| Loading | Matching card geometry; theme-aware skeletons |

Navigation remains Feed, Discover, Saved, and Profile. Selected destinations use
Ocean Ink indicator and filled icons.

## Verification

ThemeContrastTest checks light/dark scheme pairs for a minimum 4.5:1 normal-text
contrast ratio (body, metadata, primary/secondary buttons, selected controls,
errors). It is not a substitute for screen-level accessibility testing.

The user-facing app name is TooBrief. Package/bundle IDs and preference keys
remain compatible.

## Release Checks Still Required

- Native screenshots at compact phone, regular phone, landscape, and tablet sizes.
- Light, dark, and system appearance; app text sizes plus Android/iOS font scaling.
- Long headlines, non-Latin scripts, missing images, video, and slow/offline loads.
- Whole-post swipes; horizontal category changes; pull-to-refresh; bookmark/share/listen.
- Screen-reader traversal; reduce-motion behavior for sparks.
- iOS compilation and device verification on macOS/Xcode.
