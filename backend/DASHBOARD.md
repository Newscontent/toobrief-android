# API Admin Dashboard

The web admin UI lives in a **separate repository**:

**https://github.com/Newscontent/api-dashboard**

- Edit design, pages, and styles only in `api-dashboard`.
- The Trusted News API repo keeps backend routes, auth, and data logic only.
- On deploy, Docker clones `api-dashboard`, runs `npm run build`, and serves `dist/` at `/admin`.

## Rebuild after dashboard changes

```bash
cd backend
docker compose build api
docker compose up -d api
```

Set `GITHUB_TOKEN` in `backend/.env` (for private repo clone during build) and optional `API_DASHBOARD_REF` to pin a branch or tag.

## Local dashboard development

```bash
git clone https://github.com/Newscontent/api-dashboard.git
cd api-dashboard
npm install
npm run dev
```
