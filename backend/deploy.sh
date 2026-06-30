#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

if [ ! -f .env ]; then
  cp .env.example .env
  echo "Created .env from .env.example — edit POSTGRES_PASSWORD before production."
fi

docker compose pull
docker compose build --no-cache api
docker compose up -d

echo "Waiting for API health..."
for i in $(seq 1 30); do
  if curl -fsS http://localhost/health >/dev/null 2>&1 || \
     curl -fsS http://127.0.0.1:8000/health >/dev/null 2>&1; then
    echo "API is up."
    exit 0
  fi
  sleep 2
done

echo "API did not become healthy in time. Check: docker compose logs -f api"
exit 1
