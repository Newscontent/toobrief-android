# 06 — Deployment & CI/CD

## Overview

```mermaid
flowchart LR
    Dev[Developer push to main]
    GH[GitHub Actions]
    VPS[VPS Docker]
    Users[Android users]

    Dev -->|backend/** changed| GH
    GH -->|SSH deploy| VPS
    Dev -->|android changes| GH
    GH -->|build APK/AAB| Artifacts[GitHub Artifacts]
    VPS -->|api.cubicalrants.cloud| Users
    Artifacts -->|Play Store manual upload| Users
```

---

## GitHub Actions workflows

### Android CI — `.github/workflows/android-ci.yml`

| Trigger | Jobs |
|---------|------|
| Push/PR to `main`, `master`, `develop` | `build-and-test` |
| Push tag `v*` (e.g. `v1.0.0`) | `release-bundle` |

**build-and-test steps:**
1. JDK 17
2. Optional decode `GOOGLE_SERVICES_JSON`
3. `:shared:testAndroidHostTest`
4. `:androidApp:assembleDebug`
5. `:androidApp:lintDebug`
6. Upload debug APK (on `main` push only)

**release-bundle steps:**
1. Decode keystore from secrets
2. `:androidApp:bundleRelease`
3. Upload release AAB

**Secrets:** see [../GITHUB_SECRETS.md](../GITHUB_SECRETS.md)

---

### Deploy Backend — `.github/workflows/deploy-backend.yml`

| Trigger | Action |
|---------|--------|
| Push to `main`/`master` when `backend/**` changes | Auto deploy |
| Manual “Run workflow” | Deploy on demand |

**What it does on VPS:**
```bash
cd /opt/trusted-news   # or nested path — see workflow
git fetch origin main
git reset --hard origin/main
cd backend
docker compose pull
docker compose build api
docker compose up -d postgres api
# Health check: curl http://127.0.0.1:8000/health
```

**You do NOT need to run `deploy-api-only.sh` manually** if this workflow succeeds.

---

## Manual VPS deploy (fallback)

Use when CI fails or for first-time setup.

```bash
ssh root@76.13.25.110
cd /opt/trusted-news
git pull origin main
cd backend
cp .env.example .env   # first time only — set POSTGRES_PASSWORD
./deploy-api-only.sh
```

Verify:
```bash
curl http://127.0.0.1:8000/health
```

### HTTPS (api.cubicalrants.cloud)

Nginx/Caddy in front of port 8000 — see:
- `backend/nginx-api.conf.example`
- `backend/Caddyfile` (optional Docker profile `with-caddy`)

DNS: `api` A record → `76.13.25.110`

---

## Deploy legal pages

```bash
cd backend
./sync-legal-pages.sh
```

Copies `docs/privacy-policy.html` and `docs/terms-of-service.html` to VPS web root.  
Must be served at:
- https://cubicalrants.cloud/privacy
- https://cubicalrants.cloud/terms

---

## Android release to Play Store

CI builds the AAB; **upload is manual** (or add Fastlane later).

1. Tag release: `git tag v1.0.0 && git push origin v1.0.0`
2. Download AAB from **Actions → release-bundle → Artifacts**
3. Upload to [Google Play Console](https://play.google.com/console)
4. Complete store listing — see [../SETUP.md](../SETUP.md) §6

| Field | Value |
|-------|-------|
| Package name | `com.prod.contentnews` |
| Privacy policy URL | `https://cubicalrants.cloud/privacy` |

---

## Environment variables (backend)

| Variable | Default | Purpose |
|----------|---------|---------|
| `POSTGRES_PASSWORD` | `news` | DB password — **change in production** |
| `INGEST_INTERVAL_MINUTES` | `30` | RSS poll interval |
| `DATABASE_URL` | set in compose | Postgres connection |
| `CADDY_EMAIL` | — | Let’s Encrypt (if using Caddy) |

Set in `backend/.env` on VPS (never commit).

---

## Rollback

### Backend
```bash
ssh root@76.13.25.110
cd /opt/trusted-news
git log -3 --oneline
git reset --hard <previous-commit-sha>
cd backend && docker compose build api && docker compose up -d api
```

### Android
Ship previous Play Store version; users update from Play Store.

---

## Monitoring

| Check | Command / URL |
|-------|----------------|
| API health | `https://api.cubicalrants.cloud/health` |
| Container status | `docker compose ps` on VPS |
| API logs | `docker compose logs -f api` |
| Crashlytics | Firebase Console (if `google-services.json` configured) |

---

## Related

- [../SETUP.md](../SETUP.md) — full founder setup
- [../GITHUB_SECRETS.md](../GITHUB_SECRETS.md) — secrets
- [07-compliance-and-legal.md](07-compliance-and-legal.md)
