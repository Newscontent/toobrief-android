#!/usr/bin/env bash
# Sync legal pages from repo to nginx static directory on the VPS.
set -euo pipefail
SRC="$(dirname "$0")/../docs"
DEST="/var/www/trusted-news-legal"
mkdir -p "$DEST"
cp "$SRC/privacy-policy.html" "$DEST/privacy.html"
cp "$SRC/terms-of-service.html" "$DEST/terms.html"
chmod 644 "$DEST"/*.html
echo "Legal pages synced to $DEST"
