# API Admin Dashboard

The web admin UI lives in a **separate repository**:

**https://github.com/Newscontent/api-dashboard**

- Edit design, pages, and styles only in `api-dashboard`.
- The EyeNewz API repo keeps backend routes, auth, and data logic only.
- On deploy, build the dashboard locally and bake `dist/` into the API image (no GitHub clone required).

## Newsroom CMS + RBAC

See [docs/newsroom-cms.md](../docs/newsroom-cms.md) and
[docs/github-org-setup.md](../docs/github-org-setup.md).

- Multi-user roles: owner / admin / editor / reviewer / analyst / developer
- Editorial compose → review → publish into the same app feed (`origin=editorial`)
- Staging stack: `docker compose -f docker-compose.staging.yml up -d`

## Rebuild after dashboard or API changes

```bash
cd /opt/trusted-news/trusted-news/backend
bash scripts/build-api-image.sh
docker compose up -d api worker beat
```

This copies `../api-dashboard/dist` into `admin-ui-dist/` and builds the Docker images.
Optional `API_DASHBOARD_REF` is unused for local builds (kept for compatibility).

## Local dashboard development

```bash
cd /opt/trusted-news/api-dashboard
npm install
npm run build
```

Then run `bash scripts/build-api-image.sh` from `backend/`.
