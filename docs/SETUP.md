# TooBrief — Setup Guide

Complete setup for GitHub organization, CI/CD, VPS backend, and Play Store release.

---

## 1. GitHub Organization

### Create the org
1. Go to [https://github.com/settings/organizations](https://github.com/settings/organizations)
2. Click **New organization** → choose **Free** plan
3. Name suggestion: `toobrief` or your brand name
4. Add your personal account as **Owner**

### Create the repository
1. In the org, click **New repository**
2. Name: `trusted-news` or `Newscontent`
3. Visibility: **Private** until Play Store beta
4. Do not initialize with README if pushing existing code

### Push this project
```bash
cd c:\Users\HARSHAL\AndroidStudioProjects\Newscontent
git init
git add .
git commit -m "Initial production-ready TooBrief stack"
git branch -M main
git remote add origin git@github.com:YOUR_ORG/trusted-news.git
git push -u origin main
```

### Branch protection (recommended)
1. Org → **Settings** → **Repositories** → **Branch protection rules**
2. Protect `main`:
   - Require pull request reviews
   - Require status checks: `build-and-test`
   - Require branches to be up to date

### Team access
| Role | Permission |
|------|------------|
| You (founder) | Owner |
| Future Android dev | Write |
| CI service | via `GITHUB_TOKEN` (automatic) |

---

## 2. GitHub Actions Secrets

Go to **Repository → Settings → Secrets and variables → Actions**

### Android release signing (for tagged releases `v1.0.0`)
| Secret | Value |
|--------|-------|
| `RELEASE_KEYSTORE_BASE64` | `base64 -w0 release.keystore` output |
| `KEYSTORE_PASSWORD` | keystore password |
| `KEY_ALIAS` | `trustednews` |
| `KEY_PASSWORD` | key password |

Generate keystore locally:
```bash
keytool -genkeypair -v -keystore release.keystore -alias trustednews -keyalg RSA -keysize 2048 -validity 10000
cp keystore.properties.example keystore.properties
# Edit keystore.properties with your passwords
```

### VPS deploy (optional auto-deploy)
| Secret | Value |
|--------|-------|
| `VPS_HOST` | `76.13.25.110` |
| `VPS_USER` | `root` |
| `VPS_SSH_KEY` | Private SSH key (not password) |

---

## 3. VPS Backend Setup

### One-time server prep
```bash
ssh root@76.13.25.110

# Firewall
ufw allow OpenSSH
ufw allow 80/tcp
ufw allow 443/tcp
ufw enable

# Clone repo
mkdir -p /opt/trusted-news
cd /opt/trusted-news
git clone https://github.com/YOUR_ORG/trusted-news.git .
```

### DNS (required for HTTPS)
In your domain panel for `toobrief.com`:

| Type | Name | Value |
|------|------|-------|
| A | `api` | `76.13.25.110` |
| A | `tech` | `76.13.25.110` |
| CNAME | `technology` | `tech.toobrief.com` |
| CNAME | `eyenews` | `toobrief.com` |

Wait 5–30 minutes for propagation.

Then enable the tech vhost from `backend/nginx-tech.toobrief.conf.example` and run Certbot for `tech.toobrief.com`. Add `https://tech.toobrief.com` to `ALLOWED_ORIGINS` (already in `.env.example`).

The `eyenews` CNAME is a spelling alias (`toobrief.com` → TooBrief). It does **not** capture visits to `eyenews.com` — that is a separate domain you would have to buy. After DNS, enable `backend/nginx-eyenews.toobrief.conf.example` and `certbot --nginx -d toobrief.com`.

### Deploy backend
```bash
cd /opt/trusted-news/backend
cp .env.example .env
nano .env   # set POSTGRES_PASSWORD and CADDY_EMAIL
chmod +x deploy.sh
./deploy.sh
```

### Verify
```bash
curl https://api.toobrief.com/health
curl "https://api.toobrief.com/v1/feed?pageSize=5"
```

### Privacy pages (Play Store requirement)
Host static pages at:
- `https://toobrief.com/privacy`
- `https://toobrief.com/terms`

You can add these to your existing TooBrief site or serve via Caddy file server.

---

## 4. Android App Configuration

| Setting | Location | Value |
|---------|----------|-------|
| API URL | `androidApp/build.gradle.kts` | `https://api.toobrief.com` |
| App name | `strings.xml` | TooBrief |
| Package | `applicationId` | `com.prod.contentnews` |

### Local debug against emulator + local API
```kotlin
buildConfigField("String", "NEWS_API_BASE_URL", "\"http://10.0.2.2:8000\"")
```

### Build commands
```bash
./gradlew :androidApp:assembleDebug
./gradlew :shared:testAndroidHostTest
./gradlew :androidApp:bundleRelease   # needs keystore.properties
```

---

## 5. CI/CD Pipelines

### `android-ci.yml` (automatic)
Runs on every push/PR to `main`:
- Unit tests (`:shared:testAndroidHostTest`)
- Debug APK build
- Lint
- Uploads debug APK artifact on `main` pushes

### Release bundle (tag-triggered)
Create a release tag to build signed AAB:
```bash
git tag v1.0.0
git push origin v1.0.0
```
Download AAB from **Actions → release-bundle → Artifacts**

### `deploy-backend.yml` (optional)
- Manual: **Actions → Deploy Backend → Run workflow**
- Auto: pushes to `main` that change `backend/**`

---

## 6. Google Play Console

### Before first upload
1. Create [Google Play Developer account](https://play.google.com/console) ($25 one-time)
2. Create app → **TooBrief**
3. Complete:
   - Privacy policy URL: `https://toobrief.com/privacy`
   - Data safety form (cached articles, preferences, no account in V1)
   - Content rating questionnaire
   - News app declaration

### Upload
1. **Internal testing** track first
2. Upload AAB from CI artifact or local `bundleRelease`
3. Add testers by email
4. Fix issues → closed testing → production

### Store assets needed
- App icon (512×512)
- Feature graphic (1024×500)
- Phone screenshots (min 2)
- Short + full description

---

## 7. What Was Implemented

### Android
- `ContentNewsApplication` singleton (fixes rotation/sync bug)
- Ktor client → `https://api.toobrief.com/v1/feed`
- Fake data fallback if API unreachable
- Pull-to-refresh on feed
- Trust/license panel on feed + article
- Legal links in Settings
- Dark theme support (Material color scheme)
- Edge-to-edge insets
- ProGuard + shrink for release
- Backup/data extraction rules
- HTTPS-only network security config

### Backend (`backend/`)
- FastAPI + PostgreSQL + Caddy HTTPS
- RSS ingestion from 8 licensed tech feeds
- Endpoints: `/v1/feed`, `/v1/search`, `/v1/sync`, `/health`
- Docker Compose deployment

### CI
- `.github/workflows/android-ci.yml`
- `.github/workflows/deploy-backend.yml`

---

## 8. Remaining Before Worldwide Launch

| Item | Priority |
|------|----------|
| Publish privacy + terms pages on toobrief.com | P0 |
| Create release keystore + Play Console listing | P0 |
| Crash reporting (Firebase Crashlytics / Sentry) | P1 |
| More unit + Compose UI tests | P1 |
| Localization (es, hi, pt-BR, etc.) | P2 |
| FCM daily digest notifications | P2 |
| Server-side pagination in app (RemoteMediator) | P2 |

---

## Quick checklist

- [ ] GitHub org + repo created
- [ ] Code pushed to `main`
- [ ] GitHub Actions secrets configured
- [ ] DNS `api.toobrief.com` → VPS IP
- [ ] Backend deployed (`./deploy.sh`)
- [ ] `/health` and `/v1/feed` return data
- [ ] Privacy policy live
- [ ] Release keystore created
- [ ] Tag `v1.0.0` → CI builds AAB
- [ ] Play Console internal test uploaded
