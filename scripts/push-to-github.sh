#!/usr/bin/env bash
# Push local main to GitHub using stored credentials (after setup-github-auth.sh).
set -euo pipefail

REPO_DIR="/opt/trusted-news/trusted-news"
CREDENTIALS_FILE="/root/.config/trusted-news/github.env"

if [ ! -f "$CREDENTIALS_FILE" ]; then
  if [ -n "${GITHUB_TOKEN:-}" ]; then
    bash "${REPO_DIR}/scripts/setup-github-auth.sh"
  else
    echo "Run once: GITHUB_TOKEN=ghp_xxx bash ${REPO_DIR}/scripts/setup-github-auth.sh"
    exit 1
  fi
fi

cd "$REPO_DIR"
git push origin main
echo "Pushed to GitHub."
