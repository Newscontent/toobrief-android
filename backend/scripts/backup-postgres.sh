#!/usr/bin/env bash
# Daily PostgreSQL backup — run via cron on VPS.
set -euo pipefail

BACKEND_DIR="/opt/trusted-news/trusted-news/backend"
BACKUP_DIR="${BACKUP_DIR:-/var/backups/trusted-news}"
RETAIN_DAYS="${RETAIN_DAYS:-14}"
STAMP="$(date +%Y%m%d-%H%M%S)"
FILE="${BACKUP_DIR}/trusted_news-${STAMP}.sql.gz"

mkdir -p "$BACKUP_DIR"
cd "$BACKEND_DIR"

docker compose exec -T postgres pg_dump -U news trusted_news | gzip > "$FILE"
find "$BACKUP_DIR" -name 'trusted_news-*.sql.gz' -mtime +"$RETAIN_DAYS" -delete

echo "Backup written: $FILE"
