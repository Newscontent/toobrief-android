# EyeNewz GitHub Organization Setup

This is the operations checklist to turn the three existing repos into a
production startup workspace. **Do not create a fourth dashboard repo** —
newsroom CMS lives in `api-dashboard`.

## 1. Create the organization

1. GitHub → New organization → name `eyenewz` (or your preferred slug).
2. Transfer these repos into the org (Settings → Transfer ownership):
   - `trusted-news` (KMP apps + FastAPI backend)
   - `api-dashboard` (admin + newsroom SPA)
   - `Frontend-website` (marketing / legal)

## 2. Teams (GitHub Teams)

| Team | Members | Repo access |
|------|---------|-------------|
| `owners` | Founders | Admin on all repos |
| `backend` | API / ML / infra | Write `trusted-news`, read others |
| `android` | Android engineers | Write `trusted-news` (android paths), read others |
| `ios` | iOS engineers | Write `trusted-news` (ios paths), read others |
| `dashboard` | Frontend for admin | Write `api-dashboard`, read `trusted-news` |
| `ops` | DevOps / on-call | Write all (no force-push) |

Editors, reviewers, marketing, and ads teams get **no GitHub access** by
default — their workspace is the admin dashboard (RBAC roles).

## 3. Branch protection (`main` on every repo)

Enable on `main`:

- Require a pull request before merging
- Require at least 1 approving review
- Require status checks to pass (existing CI workflows)
- Do not allow force pushes
- Do not allow deletions

Optional CODEOWNERS:

```
# trusted-news/.github/CODEOWNERS
/backend/          @eyenewz/backend
/androidApp/       @eyenewz/android
/iosApp/           @eyenewz/ios
/shared/           @eyenewz/android @eyenewz/ios

# api-dashboard/.github/CODEOWNERS
*                  @eyenewz/dashboard
```

## 4. Environments

Create GitHub Environments:

| Environment | Purpose | Protection |
|-------------|---------|------------|
| `staging` | Staging compose / preview | No reviewers required |
| `production` | VPS deploy | Require owner approval + wait timer optional |

Move deploy secrets into environment-scoped secrets (not repository-wide):

- `SSH_PRIVATE_KEY`, `DEPLOY_HOST`, DB passwords, API keys, FCM, S3

Production deploy workflow should only run from `main` against the
`production` environment.

## 5. Dashboard workspace mapping

| Role (dashboard RBAC) | Sees |
|-----------------------|------|
| `owner` | Everything + Team & roles |
| `admin` | Ops + newsroom (no user mgmt) |
| `editor` | Newsroom compose + own analytics |
| `reviewer` | Review queue + pending pipeline |
| `analyst` | Analytics, ads, notifications, postcards |
| `developer` | Health, system, ingest (read-focused) |

Invite flow: Owner → Team & roles → Create invite → share token → Accept invite.

## 6. AI / ML hires

- Join GitHub team `backend`
- All model/prompt changes via PR → staging first
- Editorial AI draft assist never auto-publishes (human review required)
- Production dataset: additive migrations only; experiment on staging Postgres

## 7. After org transfer

Update remote URLs on the VPS and laptops:

```bash
git remote set-url origin git@github.com:eyenewz/trusted-news.git
```

Update any CI `API_DASHBOARD_REF` / checkout URLs that hardcode the old owner.
