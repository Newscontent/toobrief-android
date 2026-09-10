# TooBrief UI Design

## Direction

An editorial news reader: one story at a time, clear source attribution,
restrained controls, and photography that belongs to the story. The interface
should help readers understand the news without competing with it.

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

Android DataStore and iOS preferences migrate legacy non-India regions to India
and clear their old city/state. Indian locations, chosen languages, interests,
and reading progress are preserved. Legacy enum values remain internally for
compatibility but are not offered in the UI. Feed/search/sync requests use the
normalized India preferences. International story coverage is not censored;
this change removes foreign editions, not world-news topics.

## Visual Rules

- Use MaterialTheme semantic colors in screen code. Define palette values in
  the shared theme, not per category or per screen.
- Light mode uses white reading surfaces on a pale neutral canvas. Dark mode
  uses near-black and charcoal surfaces. Story images supply most of the color.
- Use the restrained green accent for selection, active playback, progress,
  and primary actions. Reserve error colors for actual errors.
- Pair every colored surface with its semantic foreground, particularly
  primary/onPrimary and primaryContainer/onPrimaryContainer.
- Use bold Manrope for feed headlines, Manrope for summaries and controls,
  and Newsreader for article-reader editorial headlines.
  Retain system fallback fonts for non-Latin languages and respect text scaling.
- Keep body tracking at zero. Do not vary font size with viewport width.
- Use 8 dp story corners, edge-to-edge feed media, and 18 dp reading insets.
- Use 48 dp minimum action targets. Use icons for save, share, listening, and
  opening a story, with accessible names that describe the current action.
- Do not wrap whole settings sections in decorative cards. Use rows, whitespace,
  and dividers; cards are for individual stories and repeated items.

## Reading Card

1. Story photo or native video.
2. TooBrief brand and listen/bookmark/share actions, with a read-state indicator.
3. Bold sans-serif headline, up to three lines; full headline in the article.
4. Brief summary, capped at 65 words without padding shorter source text.
5. Publisher and publication metadata.
6. Full-width story-opening footer with category metadata.

Image and video stories share the same borderless layout. The existing vertical
pager still snaps at most one page per fling, preserves page keys, and retains
image prefetching and reading-position behavior. Horizontal category switching
and pull-to-refresh remain connected to the existing feed logic.

The hero uses up to 38 percent of the card, capped at 360 dp. The card measures
the headline, 65-word brief, attribution, and footer before allocating image
height. Text uses the shared body-medium style and does not scroll inside the
post. Vertical swipes on either text or media belong to the story pager.
Attribution can occupy two lines. Compact viewports and large text settings
reduce the image share to prioritize the brief.

News photos and their progressive previews use aspect-ratio-preserving Fit,
not Crop. The full received image is centered on a neutral surface; portrait,
square, and very wide images can leave space around their edges. The image is
never stretched to fill the frame. This cannot restore content already cropped
by the publisher or image service.

The Fit change passed shared Android compilation and APK assembly. The updated
APK was installed without clearing data. A portrait light-mode emulator capture
in `build/toobrief-full-image.png` shows proportional image fitting with neutral
space above and below, while the brief and attribution remain visible. iOS and
other image aspect ratios have not been visually verified for this change.

Mind Fuel reading reserves space below the pager for its progress controls,
preventing those controls from covering the card footer.

## Screen Plan

| Screen | Implemented Treatment |
| --- | --- |
| Feed | Compact TooBrief masthead, category strip, edge-to-edge media, actions below media |
| Video feed | Same news card with native video playback and shared actions |
| Discover | Search with clear action, semantic selected filters, editorial story rows |
| Saved | Story cards, source metadata, icon-based bookmark removal, quiet empty state |
| Article | Larger editorial headline, readable body, constrained tablet width, retained trust details |
| Profile | Compact identity, reading totals and progress, Mind Fuel action, grouped icon rows |
| Settings | Shared fields and selection colors, corrected dark-mode foreground contrast |
| Mind Fuel | Theme-aware progress dashboard, weekly completion, milestones, recap sharing |
| Onboarding | TooBrief masthead, consistent fields, accessible multi-select interests |
| Loading | Matching card geometry and theme-aware skeleton surfaces |

Navigation remains Feed, Discover, Saved, and Profile. Selected destinations use
a subtle semantic indicator and filled icons; inactive destinations use outlines
where the existing icon set provides them. Larger layouts retain a navigation rail.

Mind Fuel goal labels and callback contracts are preserved. Its goal selection
is now a single radio-list screen; the introductory interstitial and animated
gradient panels have been removed.

### Profile

Profile uses a compact TooBrief header with an all-settings action, followed by
the reader avatar, name, email, and location. Guests retain Google sign-in.
Reading progress shows the current day streak and daily brief count, with a
direct Mind Fuel action. Preferences and support/account actions use unframed
rows, consistent icon sizes, and dividers. Names and preference values can wrap.

Reading preferences has its own navigation row. The entire Wi-Fi-only row is a
single accessible switch. Sign-out and deletion information are shown only for
signed-in readers. Deletion remains informational until the backend supports it.

## Verification

The subsequent 65-word, non-scrolling correction passed the Android APK build
and all 105 shared tests, including the strict word-limit regression tests.
The updated APK was installed without clearing app data. Portrait light-mode
checks confirmed complete briefs and attribution above the footer on two posts,
and a swipe starting on the summary advanced to the next post rather than
scrolling the text. Captures: `build/toobrief-65-word-post.png` and
`build/toobrief-65-word-next.png`. Other sizes, large accessibility text, and
iOS remain unverified. The screenshots below describe the previous layout.

The reference-inspired feed update uses a single card for image and video news,
with a matching loading skeleton. Its `:shared:compileAndroidMain` check passed
using one worker, a 1024 MB Gradle heap, and in-process Kotlin compilation.
The fresh Android APK build and all 105 shared tests passed. The APK was
installed on the emulator without clearing app data. Portrait light-mode
screenshots confirmed media and action placement, scrolling long summaries to
publisher attribution, and advancing to the next story by swiping the image.
Captures are in `build/toobrief-feed-check.png`,
`build/toobrief-feed-scrolled.png`, and `build/toobrief-feed-next.png`.
Dark mode, other viewport sizes, video playback, and iOS visual checks for this
update remain unverified.

The user-facing app name is TooBrief, including the startup loader, Android
launcher and widget labels, iOS product name, and app-generated share text/images.
The existing package/bundle IDs, service domains, support addresses, deep-link
scheme, network user agents, and stored preference keys are retained for
compatibility. Store listings and externally hosted content require a separate
publishing update; changing local UI text does not rename those services.

Completed in this Windows workspace:

- `:shared:compileAndroidMain`
- `:shared:testAndroidHostTest`, including the new ThemeContrastTest
- `:androidApp:assembleDebug`

ThemeContrastTest checks actual light/dark scheme pairs for a minimum 4.5:1
normal-text contrast ratio. It covers body text, metadata, primary and secondary
buttons, selected controls, and error surfaces. It is not a substitute for
screen-level accessibility testing or verification of text over photographs.

## Release Checks Still Required

- Native screenshots at compact phone, regular phone, landscape, and tablet sizes.
- Light, dark, and system appearance; app text sizes plus Android/iOS font scaling.
- Long headlines, non-Latin scripts, missing images, video, and slow/offline loads.
- Whole-post swipes starting on text and media; horizontal category
  changes; pull-to-refresh; bookmark/share/listen actions without accidental opening.
- Screen-reader traversal, announced selected states, and touch-target inspection.
- Translation of remaining English screen copy through the existing localization layer.
- iOS compilation and device verification on macOS/Xcode.

The initial emulator launch failed due to host memory pressure. During the later
Profile redesign, a connected emulator became available: the debug APK installed
successfully and the guest Profile header, identity, reading progress, and first
preference rows were visually inspected at 1080 x 2400 in light mode. The capture
is available locally at `build/toobrief-profile.png`. The lower-page capture
showed a different screen, so lower-page interactions remain unverified. This
does not constitute full device-level accessibility or release approval.