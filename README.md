# TooBrief Android (`toobrief-android`)

Play Store app + Kotlin Multiplatform `shared/` UI. This repo is **not** the news API.

**Status:** Production (Play Store)  
**Who clones this:** Android developers (`@Newscontent/android`)  
**Live:** [Play Store](https://play.google.com/store/apps/details?id=com.prod.contentnews) · package `com.prod.contentnews`  
**API:** https://api.toobrief.com  
**Releases:** GitHub Releases from existing `v*` tags (AAB is uploaded to Play **manually**)  
**Issues:** [TooBrief Issue Dashboard](https://github.com/orgs/Newscontent/projects/1)  
**Start here for the whole product:** [toobrief-docs](https://github.com/Newscontent/toobrief-docs)

The FastAPI backend lives in **[toobrief-backend](https://github.com/Newscontent/toobrief-backend)**. iOS is in this same repo (`iosApp/`) and talks to the same API as Android. **[Run on a Mac in Xcode](docs/IOS_XCODE_RUN.md).**

## Modules

| Module | Purpose |
|--------|---------|
| `androidApp` | Android shell, WorkManager sync, release config |
| `iosApp` | Xcode host; Compose UI from `shared/` |
| `shared` | Compose UI, domain, Room (Android), Ktor client |

## Day-1 setup

```bash
git clone git@github.com:Newscontent/toobrief-android.git
cd toobrief-android
./gradlew :androidApp:assembleDebug
./gradlew :shared:testAndroidHostTest
```

Open the repo root in Android Studio. API base URL: `https://api.toobrief.com` (see `androidApp/build.gradle.kts`).

Optional Firebase: `androidApp/google-services.json` (never commit). Optional signing: `keystore.properties.example`.

## Architecture

```
RSS feeds → toobrief-backend ingest → PostgreSQL → /v1/feed API
                                                      ↓
                             Ktor client → Room cache → Compose UI
```

## Team onboarding

**[toobrief-docs](https://github.com/Newscontent/toobrief-docs)**

## Shipping

| | |
|--|--|
| How we ship | Signed AAB on tag `v*` (CI artifact). Play Store upload is **manual**. |
| Packages | We do **not** publish GitHub Packages or Maven Central. |
| License | Proprietary — TooBrief |

Old GitHub name: `trusted-news` (backend and iOS were split out).
