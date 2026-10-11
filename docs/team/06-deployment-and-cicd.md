# 06 — Deployment & CI/CD

## Overview

```mermaid
flowchart LR
    Dev[Developer push to main]
    GH[GitHub Actions android-ci]
    BE[toobrief-backend deploy]
    Users[Android users]

    Dev -->|android changes| GH
    GH -->|build APK/AAB| Artifacts[GitHub Artifacts]
    BE -->|api.toobrief.com| Users
    Artifacts -->|Play Store manual upload| Users
```

Backend deploys are **owned by** [toobrief-backend](https://github.com/Newscontent/toobrief-backend). This repo’s `deploy-backend.yml` is a no-op stub.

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

### Deploy Backend — moved

`.github/workflows/deploy-backend.yml` only prints a pointer. Use **Actions → Deploy Backend** on `Newscontent/toobrief-backend` (`workflow_dispatch`), or deploy on the VPS under `/opt/toobrief-backend`.

Admin SPA: https://api.toobrief.com/admin

---

## Android release to Play Store

CI builds the AAB; **upload is manual** (or add Fastlane later).

1. Tag release: `git tag v1.0.0 && git push origin v1.0.0`
2. Download AAB from **Actions → release-bundle → Artifacts**
3. Upload to [Google Play Console](https://play.google.com/console)

| Field | Value |
|-------|-------|
| Package name | `com.prod.contentnews` |
| Privacy policy URL | `https://toobrief.com/privacy` |

---

## Legal / marketing site

Canonical pages and App Links hosting: [toobrief-website](https://github.com/Newscontent/toobrief-website). Do not treat `docs/*.html` or `docs/website/` in this repo as the live source of truth.

---

## Monitoring

| Check | Command / URL |
|-------|----------------|
| API health | `https://api.toobrief.com/health` |
| Admin | `https://api.toobrief.com/admin` |
| Crashlytics | Firebase Console (if `google-services.json` configured) |

---

## Related

- [../GITHUB_SECRETS.md](../GITHUB_SECRETS.md) — Android secrets
- [07-compliance-and-legal.md](07-compliance-and-legal.md)
- [toobrief-backend](https://github.com/Newscontent/toobrief-backend) — API deploy
