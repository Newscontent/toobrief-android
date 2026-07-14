#!/usr/bin/env bash
# Deploy without Caddy (avoids port 80 conflict). API on :8000
# Uses APScheduler inside the API (USE_CELERY_INGEST=false) — no Redis/worker required.
set -euo pipefail
cd "$(dirname "$0")"

if [ ! -f .env ]; then
  cp .env.example .env
  echo "Created .env — set POSTGRES_PASSWORD, API_KEY, and ADMIN_JWT_SECRET before production."
  exit 1
fi

# shellcheck disable=SC1091
source .env 2>/dev/null || true
if [ -z "${POSTGRES_PASSWORD:-}" ] || [ "${POSTGRES_PASSWORD}" = "change-me-in-production" ] || [ "${POSTGRES_PASSWORD}" = "news" ]; then
  echo "ERROR: Set a strong POSTGRES_PASSWORD in backend/.env before deploying."
  exit 1
fi

docker compose -f docker-compose.api-only.yml pull postgres 2>/dev/null || true
docker compose -f docker-compose.api-only.yml build --no-cache api
docker compose -f docker-compose.api-only.yml up -d

echo "Waiting for API..."
for i in $(seq 1 60); do
  if curl -fsS http://127.0.0.1:8000/health >/dev/null 2>&1; then
    echo "API healthy at http://127.0.0.1:8000 (single-process ingest via APScheduler)"
    echo "Next: point api.eyenewz.com to this server and use nginx-api.conf.example"
    exit 0
  fi
  sleep 2
done
echo "API not healthy. Run: docker compose -f docker-compose.api-only.yml logs -f api"
exit 1
