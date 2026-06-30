# Trusted News

Kotlin Multiplatform tech news reader with offline-first Android app and self-hosted RSS API.

## Modules

| Module | Purpose |
|--------|---------|
| `androidApp` | Android shell, WorkManager sync, release config |
| `shared` | Compose UI, domain, Room, DataStore, Ktor client |
| `backend` | FastAPI + PostgreSQL + RSS ingestion (Docker) |

## Quick start

### Android
```bash
./gradlew :androidApp:assembleDebug
./gradlew :shared:testAndroidHostTest
```

API base URL: `https://api.cubicalrants.cloud` (see `androidApp/build.gradle.kts`).

### Backend (VPS)
```bash
cd backend
cp .env.example .env
./deploy.sh
```

## Full setup guide

See **[docs/SETUP.md](docs/SETUP.md)** for:
- GitHub organization + repository
- GitHub Actions CI/CD secrets
- VPS + DNS + Docker deployment
- Play Store release checklist

## Architecture

```
RSS feeds → backend ingest → PostgreSQL → /v1/feed API
                                              ↓
                         Ktor client → Room cache → Compose UI
```

## License

Proprietary — CubicalRants / Trusted News.
