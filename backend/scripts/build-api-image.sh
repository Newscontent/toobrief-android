#!/usr/bin/env bash
# Build API/worker/beat images from local api-dashboard (no GitHub token required).
set -euo pipefail
BACKEND="$(cd "$(dirname "$0")/.." && pwd)"
DASHBOARD="$(cd "$BACKEND/../../api-dashboard" && pwd)"

if [[ ! -d "$DASHBOARD" ]]; then
  echo "Missing api-dashboard at $DASHBOARD"
  exit 1
fi

echo "Building admin UI from $DASHBOARD …"
(
  cd "$DASHBOARD"
  if [[ ! -d node_modules ]]; then
    npm ci
  fi
  npm run build
)

rm -rf "$BACKEND/admin-ui-dist"
mkdir -p "$BACKEND/admin-ui-dist"
cp -a "$DASHBOARD/dist/." "$BACKEND/admin-ui-dist/"

echo "Building Docker images…"
cd "$BACKEND"
docker compose build api worker beat
echo "Done. Start with: docker compose up -d api worker beat"
