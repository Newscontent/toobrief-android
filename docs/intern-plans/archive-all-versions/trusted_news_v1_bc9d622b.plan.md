---
name: Trusted News V1
overview: "Build the first production slice of a privacy-first Android news app: a focused tech news feed with offline support, source transparency, personalization controls, and a scalable architecture foundation."
todos:
  - id: module-foundation
    content: Create the minimal multi-module Android foundation and dependency setup.
    status: completed
  - id: domain-data-core
    content: Define article/source/category models, repository contracts, Room schema, and DataStore preferences.
    status: completed
  - id: feed-slice
    content: Build the first offline-capable feed and article detail flow with fake/local data.
    status: completed
  - id: source-controls
    content: Add category hiding, publisher blocking, keyword blocking, and saved articles.
    status: completed
  - id: sync-backend-contract
    content: Add network contracts, sync policy, WorkManager jobs, and backend API assumptions.
    status: completed
  - id: quality-hardening
    content: Add tests, lint/CI path, release optimization, backup rules, and performance checks.
    status: completed
isProject: false
---

# Trusted News V1 Plan

## Product Scope

Start with a narrow V1 instead of broad general news: AI, programming, cybersecurity, startups, developer tools, jobs, cloud, Android, open source, and major tech companies. Defer sports, entertainment, broad politics, recommendations, social features, and monetization until the core trust loop works.

V1 user promise: open the app, read a concise trusted feed, hide what you do not want, save useful stories, and finish in under 5 minutes.

## Repository Reality

The current project is a fresh single-module Compose starter at [app](app) with template UI/tests only. It has Material 3 already, but lacks Navigation Compose, ViewModel, DI, Room, DataStore, Paging, WorkManager, networking, feature modules, real tests, CI, release hardening, and news functionality.

Key existing files to evolve first:

- [settings.gradle.kts](settings.gradle.kts) currently includes only `:app`.
- [app/build.gradle.kts](app/build.gradle.kts) currently contains only template Compose dependencies and release optimization is disabled.
- [app/src/main/java/com/prod/content/MainActivity.kt](app/src/main/java/com/prod/content/MainActivity.kt) currently hosts the starter UI directly.
- [app/src/main/AndroidManifest.xml](app/src/main/AndroidManifest.xml) needs later security review before auth or local sensitive data exist.

## Android Architecture

Create a minimal modular foundation before adding screens:

- `:app` for application wiring, root navigation, theme, and DI bootstrap.
- `:core:model` for shared immutable models such as `Article`, `Publisher`, `Category`, and `UserPreference`.
- `:core:database` for Room entities, DAOs, migrations, and offline storage.
- `:core:network` for API DTOs, API client, request interceptors, and source adapters.
- `:core:datastore` for category, publisher, keyword, theme, and digest preferences.
- `:core:domain` for repository interfaces and use cases.
- `:feature:feed`, `:feature:article`, `:feature:saved`, `:feature:settings`, and `:feature:search` as the first feature modules.

Use Kotlin only, Jetpack Compose, Material 3, MVVM, Repository Pattern, Coroutines, Flow, Room, WorkManager, Navigation Compose, Paging 3, and DataStore. Use Hilt for DI unless you prefer another DI framework before implementation starts.

## First User-Facing Slice

Implement these in order:

1. Feed screen with concise article cards: headline, factual summary, source, published time, category, and reading time.
2. Article detail screen that opens the source link clearly and keeps source attribution visible.
3. Category controls so users can hide unwanted categories completely.
4. Publisher blocking and keyword blocking through settings.
5. Save article and offline reading support.
6. Background sync using WorkManager with conservative battery/network constraints.
7. Basic search over locally cached articles, then server-backed search later.

Do not build infinite engagement mechanics, comments, likes, streaks, autoplay, complex animations, or opaque recommendation ranking in V1.

## Backend Architecture

Plan for a backend even if Android starts with mock/dev data first:

- Ingestion workers pull from licensed RSS feeds, official APIs, publisher APIs, company blogs, government APIs, GitHub releases, research feeds, SEC filings, and product announcements.
- Normalization stores canonical articles, source metadata, categories, summaries, duplicates, and licensing status.
- Deduplication groups the same story across sources before mobile delivery.
- Editorial quality checks reject clickbait, opinion disguised as news, sensational wording, and unlicensed content.
- Public mobile API serves paginated feeds, article details, search, saved/read state sync, blocked publishers, blocked keywords, hidden categories, unread counters, and daily digest.
- Caching uses Redis at API level and CDN for images/assets.
- Search uses OpenSearch or Typesense early; graduate to Elasticsearch/OpenSearch at scale.
- Notifications use FCM and digest jobs, never spammy breaking-news defaults.
- Analytics are privacy-first: aggregate product health, latency, retention, source quality, and feature usage without invasive tracking.

Legal model: do not assume full article reuse. Store and display licensed summaries/metadata only when permitted, link prominently to original sources, and use publisher/API terms that allow commercial aggregation.

## Trust And Editorial Rules

Every article must satisfy:

- Clear original source and published time.
- Concise factual summary around 60 words.
- No misleading headline rewriting.
- No duplicate story spam.
- No AI-generated filler.
- Clear separation between news, press releases, sponsored content, and opinion.
- User controls for hiding categories, publishers, and keywords.

Sponsored content may exist later only if clearly labeled and never mixed deceptively into trusted news ranking.

## Monetization Ranking

Preserves trust best:

1. Job listings and recruitment partnerships for tech audiences.
2. API licensing for curated/news intelligence feeds.
3. Enterprise dashboards for teams and researchers.
4. Sponsored newsletters with clear labeling.
5. Affiliate opportunities only where relevant and disclosed.
6. Native advertising only if clearly labeled and frequency-capped.
7. Sponsored content only with strong separation and editorial controls.

Avoid subscriptions initially because they slow adoption and can distract from proving daily utility. Avoid opaque native ads early because they threaten the core trust promise.

## Quality Gates

Before expanding features:

- Add real unit tests for use cases, repositories, sync policy, and preference filtering.
- Add Compose UI tests for feed, hide category, block publisher, save article, and offline states.
- Add CI for build, unit tests, lint, and instrumentation path when available.
- Enable release optimization, shrinking, and sensible keep rules.
- Add backup/data extraction rules before auth or tokens are stored.
- Add baseline profile or macrobenchmark coverage once feed scrolling exists.

## Build Order

1. Establish Gradle modules and dependencies.
2. Add core models, Room schema, DataStore preferences, and repository contracts.
3. Build feed UI with local fake repository first.
4. Add Navigation Compose and feature boundaries.
5. Add network layer and backend contract models.
6. Add offline-first Paging from Room plus remote sync.
7. Add user controls: categories, publishers, keywords, saved articles.
8. Add WorkManager digest/background sync.
9. Add tests, lint/CI, and release hardening.
10. Only then evaluate personalization, recommendations, and monetization experiments.

## Feature Review Standard

For every future feature, evaluate: problem validation, user value, startup value, simpler alternatives, why users would love it, why users would hate it, Android implementation, Kotlin architecture, backend architecture, UX flow, edge cases, performance, security, scalability, cost, and build now/later/never decision.