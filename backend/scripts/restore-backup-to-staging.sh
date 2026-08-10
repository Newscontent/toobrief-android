#!/usr/bin/env bash
# Restore a production pg_dump into the STAGING database only.
# Never points at production postgres.
set -euo pipefail

BACKUP_FILE="${1:-}"
if [[ -z "$BACKUP_FILE" || ! -f "$BACKUP_FILE" ]]; then
  echo "Usage: $0 /path/to/trusted_news-YYYYMMDD.sql.gz"
  exit 1
fi

BACKEND_DIR="$(cd "$(dirname "$0")/.." && pwd)"
cd "$BACKEND_DIR"

echo "Restoring $BACKUP_FILE into staging (trusted_news_staging)…"
docker compose -f docker-compose.staging.yml exec -T postgres-staging \
  psql -U news -d postgres -c "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname='trusted_news_staging' AND pid <> pg_backend_pid();" \
  || true
docker compose -f docker-compose.staging.yml exec -T postgres-staging \
  psql -U news -d postgres -c "DROP DATABASE IF EXISTS trusted_news_staging;"
docker compose -f docker-compose.staging.yml exec -T postgres-staging \
  psql -U news -d postgres -c "CREATE DATABASE trusted_news_staging OWNER news;"

gunzip -c "$BACKUP_FILE" | docker compose -f docker-compose.staging.yml exec -T postgres-staging \
  psql -U news -d trusted_news_staging

echo "Restore complete. Run migrations on staging API:"
echo "  docker compose -f docker-compose.staging.yml exec api-staging alembic -c /app/alembic.ini upgrade head"
