#!/usr/bin/env bash
# Deploy without Caddy (avoids port 80 conflict). API on :8000
set -euo pipefail
cd "$(dirname "$0")"

if [ ! -f .env ]; then
  cp .env.example .env
  echo "Created .env — edit POSTGRES_PASSWORD before production."
fi

docker compose -f docker-compose.api-only.yml pull postgres 2>/dev/null || true
docker compose -f docker-compose.api-only.yml build --no-cache api
docker compose -f docker-compose.api-only.yml up -d

echo "Waiting for API..."
for i in $(seq 1 30); do
  if curl -fsS http://127.0.0.1:8000/health >/dev/null 2>&1; then
    echo "API healthy at http://127.0.0.1:8000"
    echo "Next: point api.cubicalrants.cloud to this server and use nginx-api.conf.example"
    exit 0
  fi
  sleep 2
done
echo "API not healthy. Run: docker compose -f docker-compose.api-only.yml logs -f api"
exit 1
