# TooBrief app design refresh — 14 October 2026

## Design direction

An editorial news app: warm paper in light mode, warm charcoal in dark mode, coral for actions and selected states, and amber for reading progress. Newsreader gives section and article headings a magazine character; Manrope keeps the brief, controls and metadata legible. The launcher mark remains TooBrief’s existing mark. Motion stays short and purpose-driven; the existing reduced-motion setting continues to control reading rewards.

Core colors: light canvas `#FFF6F1`, light card `#FFFFFF`, ink `#271B19`, coral `#B43F2E`, dark canvas `#140F10`, dark card `#21191A`, dark coral `#FF927C`, reward amber `#F2B84B`/`#FFCA69`.

## Implemented in the shared app

- Shared Material light/dark palettes, headings, surfaces and corner radii; pages using theme colors inherit the new design.
- Feed: accessible selected category pills, complete summary/title postcard layout from the accompanying postcard update, compact related row, and compact labeled bottom navigation. Related-story and Unfold overlays use the same warm dark surfaces.
- Videos: black player remains unobstructed; publisher, one-line title and 48dp actions sit on a themed strip below it.
- Discover: clearer heading hierarchy, focused search surface and matching category colors.
- Saved: library heading, improved saved-card image/title/category hierarchy and a centered empty state.
- Profile: compact reading-space header and matching settings/learning surfaces. Personalization vote targets now meet 48dp and use theme colors.
- Article detail: warm canvas, category label, editorial headline, readable full brief and consistent media rounding.
- Onboarding: replaced the two old blue/gray illustrations with TooBrief-specific warm editorial artwork.
- Existing routes, data loading, news ranking, account actions, playback controls, save/share, settings and notification code remain connected. This design refresh does not certify those behaviors on a physical device.

## Onboarding artwork

Generated with the built-in `imagegen` tool using these project prompts:

1. `stylized-concept` — warm ivory phone with one abstract India-inspired news image and short line shapes, layered paper cards, coral lines, paper texture, warm ivory/ink/coral/apricot/gold palette; no words, logo or blue. Saved as `shared/src/commonMain/composeResources/drawable/onboarding_editorial_1.png`.
2. `stylized-concept` — a reader beside three overlapping paper story cards, coral upward-swipe arc, subtle gold insight spark, dark warm ink/coral/apricot palette; no words, logo or blue. Saved as `shared/src/commonMain/composeResources/drawable/onboarding_editorial_2.png`.

The generated assets are PNGs totaling approximately 4.5 MB. They are packaged locally and need no network request at onboarding. They increase APK size versus the old small JPEG illustrations; evaluate compression before a Play release if download size is a priority.

## Verification and release state

The light and dark color-scheme test checks at least 4.5:1 contrast for primary text, metadata, controls and reward surfaces. The selected feed pill now uses the theme’s paired foreground color in both modes.

Final build: `:shared:testAndroidHostTest :androidApp:testDebugUnitTest :androidApp:assembleDebug` completed successfully in 2m 16s. Shared tests: 154 passed; Android app tests: 4 passed; zero failures or skips. `git diff --check` passed. Debug APK is `androidApp/build/outputs/apk/debug/androidApp-debug.apk`, version 1.6.20 (30), 35,691,472 bytes, SHA-256 `bc080d1d13d9f2634dbdcf496f377dacc00088bd9405b37f50bbfeea85100588`. Build log: `/tmp/toobrief-full-ui-verified-20261014.log`. This debug APK is not signed with the Play release key and cannot update a Play installation.

There is no attached Android device or emulator. Final review still needs a small and midrange phone in light/dark mode, large fonts, screen reader focus, category swipes, video controls, onboarding transitions and release signing. The current Play release is unchanged until a signed update is published.

## Screenshot review refinement — 14 October 2026

The follow-up review showed unused white space between the related row and the story footer, plus overly rounded category/navigation controls. The postcard now wraps its actual story content up to the available page height. Its footer follows the brief and related row directly, and the image can take more free space when the brief is short. Long stories still scroll inside the same card without clipping their title or summary.

The category rail is a plain text tab row with a small underline, and the bottom navigation has plain icons and labels with a 48dp minimum touch height plus Android's required system navigation inset. Follow and category controls are text actions. Related stories use a thin divider and small square thumbnails. No user action or data route was removed.

Verification: 155 shared Android host tests and 4 Android app unit tests passed; `:androidApp:assembleDebug` succeeded. Build log: `/tmp/toobrief-ui-refinement-20261014.log`. No connected phone or emulator was available for visual or gesture testing. The Play release still needs signing and rollout.
