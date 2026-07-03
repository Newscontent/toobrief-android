#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."

BACKUP_DIR="${BACKUP_DIR:-./backups}"
mkdir -p "$BACKUP_DIR"

STAMP="$(date +%Y%m%d_%H%M%S)"
OUT_FILE="$BACKUP_DIR/trusted_news_${STAMP}.sql.gz"

echo "Writing backup to $OUT_FILE"
docker compose exec -T postgres pg_dump -U news trusted_news | gzip > "$OUT_FILE"

find "$BACKUP_DIR" -name 'trusted_news_*.sql.gz' -mtime +14 -delete

echo "Backup complete."
