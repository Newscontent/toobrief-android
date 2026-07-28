# CI / CD for trusted-news

## Repos

| Repo | Role | Actions |
|------|------|---------|
| [Newscontent/trusted-news](https://github.com/Newscontent/trusted-news) | Android app + Python backend + VPS deploy | **Primary** — CI + Deploy Backend |
| [Newscontent/api-dashboard](https://github.com/Newscontent/api-dashboard) | Admin UI (Vite) | Build CI; baked into API image on VPS deploy |
| [Newscontent/Frontend-website](https://github.com/Newscontent/Frontend-website) | Marketing site | GitHub Pages deploy |

## What runs on pull requests / pushes (`trusted-news`)

Workflow: [`.github/workflows/ci.yml`](../.github/workflows/ci.yml)

1. **Detect paths** — decides whether backend and/or Android changed.
2. **Backend** ([`backend-ci.yml`](../.github/workflows/backend-ci.yml)) when `backend/**` (or related workflow files) change:
   - Ruff lint + format check
   - Model import smoke check
   - `pytest` against a Postgres 16 service
3. **Android** ([`android-ci.yml`](../.github/workflows/android-ci.yml)) when app/Gradle paths change, or on `v*` tags:
   - Shared unit tests, `assembleDebug`, lint
   - Uploads debug APK on PRs and `main`
   - On `v*` tags: signed release AAB (needs keystore secrets)

Branch protection (recommended on `main`): require the **CI** workflow to succeed before merge.

## What deploys on `main` (`trusted-news`)

Workflow: [`.github/workflows/deploy-backend.yml`](../.github/workflows/deploy-backend.yml)

Triggers:

- Push to `main` / `master` that touches `backend/**` or the deploy workflow
- Manual **Run workflow** (`workflow_dispatch`)

On the VPS (`/opt/trusted-news`):

1. `git fetch` + `reset --hard origin/main` for `trusted-news`
2. If `/opt/trusted-news/api-dashboard` exists: pull `main`, `npm ci` + `npm run build`, copy into `backend/admin-ui-dist/`
3. `docker compose build api worker beat` (all three — Celery must not keep stale code)
4. `docker compose up -d postgres redis api worker beat`
5. Wait for `http://127.0.0.1:8000/health`

Local equivalent (no GitHub):

```bash
cd /opt/trusted-news/trusted-news/backend
./scripts/build-api-image.sh   # builds dashboard + api/worker/beat
docker compose up -d postgres redis api worker beat
```

## Required GitHub secrets (`trusted-news`)

### Deploy (Deploy Backend)

| Secret | Purpose |
|--------|---------|
| `VPS_HOST` | Server hostname or IP |
| `VPS_USER` | SSH user |
| `VPS_SSH_KEY` | Private key for SSH |

### Android (optional but needed for Firebase / release)

| Secret | Purpose |
|--------|---------|
| `GOOGLE_SERVICES_JSON` | Base64 of `androidApp/google-services.json` |
| `RELEASE_KEYSTORE_BASE64` | Base64 of release keystore (tag builds) |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Key alias |
| `KEY_PASSWORD` | Key password |

## Secrets that must stay off git

- Firebase Admin SDK JSON (VPS: `backend/secrets/firebase-adminsdk.json`, env `FCM_SERVICE_ACCOUNT_FILE`)
- `backend/.env`, keystores, deploy private keys

## Ops checklist after a backend deploy

1. GitHub → Actions → **Deploy Backend** → green
2. On VPS: `docker compose ps` shows `api`, `worker`, `beat` healthy/up
3. Confirm worker has current code, e.g.:

```bash
cd /opt/trusted-news/trusted-news/backend
docker compose exec -T worker python -c \
  "import inspect; from push_digest_service import pick_digest_article; print(inspect.signature(pick_digest_article))"
```

Expect `require_unpushed` in the signature for digest sends.
