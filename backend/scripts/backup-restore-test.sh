#!/usr/bin/env bash
# Weekly backup restore-test: prove dumps are valid WITHOUT touching production.
# Cron example (Sunday 04:30 UTC):
#   30 4 * * 0 /opt/trusted-news/trusted-news/backend/scripts/backup-restore-test.sh
set -euo pipefail

BACKUP_DIR="${BACKUP_DIR:-/var/backups/trusted-news}"
BACKEND_DIR="$(cd "$(dirname "$0")/.." && pwd)"
LATEST="$(ls -1t "$BACKUP_DIR"/trusted_news-*.sql.gz 2>/dev/null | head -1 || true)"

if [[ -z "$LATEST" ]]; then
  echo "ERROR: no backups found in $BACKUP_DIR"
  exit 1
fi

echo "Testing restore of $LATEST into staging…"
cd "$BACKEND_DIR"
docker compose -f docker-compose.staging.yml up -d postgres-staging
sleep 5
"$BACKEND_DIR/scripts/restore-backup-to-staging.sh" "$LATEST"
echo "OK: restore-test passed at $(date -u +%Y-%m-%dT%H:%M:%SZ)"
