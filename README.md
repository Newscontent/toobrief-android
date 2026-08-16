# EyeNewz Android (`eyenewz-android`)

Play Store app + Kotlin Multiplatform `shared/` UI. This repo is **not** the news API.

**Who clones this:** Android developers  
**Live:** Play Store package `com.prod.contentnews`  
**API:** https://api.eyenewz.com  
**Start here for the whole product:** [eyenewz-docs](https://github.com/Newscontent/eyenewz-docs)

The FastAPI backend lives in **[eyenewz-backend](https://github.com/Newscontent/eyenewz-backend)**. iOS is in this same repo (`iosApp/`) and talks to the same API as Android. **[Run on a Mac in Xcode](docs/IOS_XCODE_RUN.md).**

## Modules

| Module | Purpose |
|--------|---------|
| `androidApp` | Android shell, WorkManager sync, release config |
| `iosApp` | Xcode host; Compose UI from `shared/` |
| `shared` | Compose UI, domain, Room (Android), Ktor client |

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
