#!/usr/bin/env bash
# Sync landing page from repo to nginx static directory on the VPS.
set -euo pipefail
SRC="$(dirname "$0")/../docs/website"
DEST="/var/www/eyenewz"
mkdir -p "$DEST"
rsync -a --delete "$SRC/" "$DEST/"
find "$DEST" -type f -exec chmod 644 {} \;
find "$DEST" -type d -exec chmod 755 {} \;
echo "Landing page synced to $DEST"
