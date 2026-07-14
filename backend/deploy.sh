#!/usr/bin/env bash
# Full production stack: postgres + redis + api + celery worker + beat
set -euo pipefail

cd "$(dirname "$0")"

if [ ! -f .env ]; then
  cp .env.example .env
  echo "Created .env from .env.example — set POSTGRES_PASSWORD, API_KEY, ADMIN_JWT_SECRET before production."
  exit 1
fi

# shellcheck disable=SC1091
source .env 2>/dev/null || true
if [ -z "${POSTGRES_PASSWORD:-}" ] || [ "${POSTGRES_PASSWORD}" = "change-me-in-production" ] || [ "${POSTGRES_PASSWORD}" = "news" ]; then
  echo "ERROR: Set a strong POSTGRES_PASSWORD in backend/.env before deploying."
  exit 1
fi
if [ -z "${ADMIN_JWT_SECRET:-}" ] || [ "${ADMIN_JWT_SECRET}" = "change-me-to-a-long-random-string" ] || [ "${ADMIN_JWT_SECRET}" = "change-me" ]; then
  echo "WARNING: ADMIN_JWT_SECRET is weak — admin login will be refused until you set a long random secret."
fi

docker compose pull
docker compose build --no-cache api
docker compose up -d postgres redis api worker beat

echo "Waiting for API health..."
for i in $(seq 1 60); do
  if curl -fsS http://localhost/health >/dev/null 2>&1 || \
     curl -fsS http://127.0.0.1:8000/health >/dev/null 2>&1; then
    echo "API is up (postgres + redis + api + worker + beat)."
    docker compose ps
    exit 0
  fi
  sleep 2
done

echo "API did not become healthy in time. Check: docker compose logs -f api"
exit 1
