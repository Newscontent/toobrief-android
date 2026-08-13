# EyeNewz Android (`eyenewz-android`)

Play Store app + Kotlin Multiplatform `shared/` UI. This repo is **not** the news API.

**Who clones this:** Android developers  
**Live:** Play Store package `com.prod.contentnews`  
**API:** https://api.eyenewz.com  
**Start here for the whole product:** [eyenewz-docs](https://github.com/Newscontent/eyenewz-docs)

The FastAPI backend lives in **[eyenewz-backend](https://github.com/Newscontent/eyenewz-backend)**. iOS lives in **[eyenewz-ios](https://github.com/Newscontent/eyenewz-ios)** — clone this repo as a sibling named `eyenewz-android` so Xcode can build `shared/`.

## Modules

| Module | Purpose |
|--------|---------|
| `androidApp` | Android shell, WorkManager sync, release config |
| `shared` | Compose UI, domain, Room, DataStore, Ktor client |

## Day-1 setup

```bash
git clone git@github.com:Newscontent/eyenewz-android.git
cd eyenewz-android
./gradlew :androidApp:assembleDebug
./gradlew :shared:testAndroidHostTest
```

Open the repo root in Android Studio. API base URL: `https://api.eyenewz.com` (see `androidApp/build.gradle.kts`).

Optional Firebase: `androidApp/google-services.json` (never commit). Optional signing: `keystore.properties.example`.

## Architecture

```
RSS feeds → eyenewz-backend ingest → PostgreSQL → /v1/feed API
                                                      ↓
                             Ktor client → Room cache → Compose UI
```

## Team onboarding

**[eyenewz-docs](https://github.com/Newscontent/eyenewz-docs)**

## License

Proprietary — EyeNewz.

Old GitHub name: `trusted-news` (backend and iOS were split out).
