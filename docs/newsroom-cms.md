# Newsroom CMS (admin dashboard)

TooBrief editorial workflow for 80-word shorts, living inside the existing admin SPA
(`api-dashboard`), backed by FastAPI routes under `/api/v1/admin/editorial/*`
and multi-user RBAC (`staff_users`).

## Roles

| Role | Access |
|------|--------|
| owner | Everything + Team & roles |
| admin | Ops + newsroom (no user management) |
| editor | Compose + submit drafts |
| reviewer | Approve / schedule / reject / unpublish |
| analyst | Analytics, ads, notifications, postcards |
| developer | Health, system, ingest |

First login with existing `ADMIN_USERNAME` / `ADMIN_PASSWORD_HASH` bootstraps an
`owner` row in `staff_users` (additive; production articles untouched).

## Editor flow

1. Newsroom → Compose
2. Paste source URL → Extract + AI draft (human must rewrite)
3. 60–100 word summary, attribution, image rights
4. Submit for review
5. Reviewer publishes → row in `articles` with `origin=editorial` → same app feed

## Schema safety

- Alembic migration `001_newsroom_cms` is additive only
- New tables: `staff_users`, `staff_invites`, `editorial_drafts`
- New article columns: `origin`, `image_rights`, `authored_by`, `editorial_draft_id`, `source_name`
- Boot still runs `create_all` + `_ensure_*` helpers as a safety net

## Staging

```bash
cd toobrief-backend   # https://github.com/Newscontent/toobrief-backend
docker compose -f docker-compose.staging.yml up -d --build
```

Restore-test (never touches prod DB):

```bash
./scripts/backup-restore-test.sh
```

## GitHub org

See [github-org-setup.md](./github-org-setup.md).
