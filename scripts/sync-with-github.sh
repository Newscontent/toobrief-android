#!/usr/bin/env bash
# Pull latest main from GitHub, then push local commits (uses stored token).
set -euo pipefail

REPO_DIR="/opt/trusted-news/trusted-news"
CREDENTIALS_FILE="/root/.config/trusted-news/github.env"

if [ ! -f "$CREDENTIALS_FILE" ]; then
  echo "Run setup first: GITHUB_TOKEN=ghp_xxx bash ${REPO_DIR}/scripts/setup-github-auth.sh"
  exit 1
fi

cd "$REPO_DIR"
git fetch origin main
git pull --rebase origin main
git push origin main
echo "Synced with GitHub main."
