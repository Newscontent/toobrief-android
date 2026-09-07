---
name: Daily Ritual Streaks
overview: Add an TooBrief-branded Daily Ritual (login-gated daily reading streak) inspired by Inshorts’ flow—welcome + one goal question, a streak dashboard, and a ritual reading mode—reusing the existing learned/streak DataStore fields instead of cloning Inshorts UI or collecting gender/age.
todos:
  - id: prefs-streak-rules
    content: "Extend UserNewsPreferences/DataStore: ritual onboarding + completed days; streak bumps on daily goal (10) completion"
    status: completed
  - id: hub-entry
    content: Add FeedHub.DailyRitual and always show in topic strip
    status: completed
  - id: ritual-ui
    content: Build gate, short onboarding, dashboard (progress, 7-day, badges, CTA)
    status: completed
  - id: wire-feed
    content: "Wire FeedScreen/ViewModel: auth gate, ritual reading mode, n/10 progress on cards"
    status: completed
isProject: false
---

# TooBrief Daily Ritual (login-gated streaks)

## Product shape (inspired by, not a clone)

Ship a **Mind Fuel Ritual** under the feed topic strip as **Daily Ritual**—TooBrief colors/copy, no Inshorts illustrations or “shorts” branding.

**V1 includes**
- Login gate (guests see teaser + Google Sign-In)
- Short first-time flow: welcome (2 steps) + **one** goal question (no gender/age)
- Dashboard: circular day progress, 7-day snapshot, simple milestone badges, **Resume / Start reading**
- Ritual feed: same card UX (100-word brief, double-tap opens original); progress toward a **daily goal of 10 learned stories**
- Streak only advances when the daily goal is completed on consecutive calendar days

**V1 excludes**
- Multi-step gender/age surveys
- Backend streak sync / cross-device (local DataStore only; defer Firebase uid sync)
- Full badge gallery / premium paywall

```mermaid
flowchart TD
  strip[Feed topic Daily Ritual] --> auth{Signed in?}
  auth -->|No| lock[Teaser + Sign in with Google]
  auth -->|Yes| onboard{Ritual onboarding done?}
  onboard -->|No| welcome[Welcome + goal question]
  onboard -->|Yes| dash[Ritual dashboard]
  dash --> feed[Ritual reading mode]
  feed -->|dwell or Got it| learn[markArticleLearned]
  learn -->|count hits 10| streak[Bump streak + day complete]
```

## Reuse what exists

| Existing | Path |
|----------|------|
| Streak fields | [`UserNewsPreferences`](shared/src/commonMain/kotlin/com/prod/contentnews/core/model/NewsModels.kt): `learnedStreakDays`, `learnedCountToday`, `lastLearnedDay`, `learnedArticleIdsToday` |
| Persist + day rollover | [`UserPreferencesDataStore.markArticleLearned`](shared/src/androidMain/kotlin/com/prod/contentnews/core/datastore/UserPreferencesDataStore.kt) |
| Auto-learn after dwell | [`FeedViewModel`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedViewModel.kt) (2s dwell) |
| Auth | [`AuthRepository`](shared/src/commonMain/kotlin/com/prod/contentnews/core/auth/AuthRepository.kt) + Settings Google Sign-In |
| Topic strip | [`FeedHub`](shared/src/commonMain/kotlin/com/prod/contentnews/core/model/FeedHub.kt) + [`FeedTopicFilter`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedTopicFilter.kt) |

## Implementation

### 1. Prefs + streak rules
Extend `UserNewsPreferences` / DataStore with:
- `hasCompletedRitualOnboarding: Boolean`
- `ritualGoalReason: String?` (from the one question)
- `ritualCompletedDays: Set<String>` (ISO dates for last 7+ days snapshot)
- `DAILY_RITUAL_GOAL = 10`

Update `markArticleLearned` so when `learnedCountToday` reaches 10 for the first time that day, mark today in `ritualCompletedDays` and increment `learnedStreakDays` only if yesterday (or first day) was also complete—**move streak bumping to goal completion**, not first learn of the day (adjust current DataStore logic carefully; keep feed “learned” badges working).

### 2. Hub entry
Add `FeedHub.DailyRitual` (display **Daily Ritual**) with categories overlapping Current Affairs / Exam / For Everyone intent. Always show this label in [`stripLabelsForFeed`](shared/src/commonMain/kotlin/com/prod/contentnews/core/model/FeedHub.kt) / [`buildFeedTopicLabels`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedTopicFilter.kt) (even if not in favorites).

### 3. Ritual UI (new composables)
New package under feed or `feature/ritual/`:
- `RitualGateScreen` — guest teaser + Sign in (reuse Settings Google button pattern)
- `RitualOnboardingScreen` — welcome (Step 1/2 copy) + goal chips (“Stay informed”, “Reading habit”, “Simplify news”, “Save time”)
- `RitualDashboardScreen` — circular progress `learnedCountToday/10`, 7-day boxes, 3–4 milestone badges (3 / 7 / 14 / 30 days unlocked by `learnedStreakDays`), CTA → ritual reading

Wire in [`FeedScreen`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt): when `selectedTopic == Daily Ritual`, show gate/onboarding/dashboard **or** vertical ritual pager (not the normal hub filter until user taps Resume).

### 4. Auth gating
Observe `authRepository.getAuthState()` in FeedViewModel (or a small `RitualViewModel`):
- `null` → gate screen
- signed in + `!hasCompletedRitualOnboarding` → onboarding
- else → dashboard / reading

Guests keep browsing other hubs; only Daily Ritual is locked. Existing thin `LearnedStreakBar` on All feed can remain as light social proof or hide for guests—default: **keep bar for all**, but **Ritual streak goal/dashboard is login-only**.

### 5. Reading mode
On “Start / Resume reading”, set topic to Daily Ritual content query (reuse `ExamAndCurrentAffairs` + `ForEveryone` categories via `feedQueryForTopic`) and show the existing `InshortsArticleCard` pager with progress chip `n/10` (and optional thin progress bar). Double-tap → open original (already done). Marking learned counts toward the ritual goal.

## Files likely touched
- [`NewsModels.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/core/model/NewsModels.kt), [`UserPreferencesDataStore.kt`](shared/src/androidMain/kotlin/com/prod/contentnews/core/datastore/UserPreferencesDataStore.kt), iOS [`InMemoryRepositories.kt`](shared/src/iosMain/kotlin/com/prod/contentnews/core/data/InMemoryRepositories.kt)
- [`FeedHub.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/core/model/FeedHub.kt), [`FeedTopicFilter.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedTopicFilter.kt)
- [`FeedScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt), [`FeedViewModel.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedViewModel.kt)
- New: `feature/ritual/*` screens + thin ViewModel
- Settings Google sign-in reuse (expect/actual button already exists)

## Out of scope for this PR
Backend `/v1/sync` streak fields, push reminders at midnight, gender/age, pixel-perfect Inshorts clone.