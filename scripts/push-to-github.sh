#!/usr/bin/env bash
# Push local main to GitHub (private repo). Requires GITHUB_TOKEN in environment.
set -euo pipefail

if [ -z "${GITHUB_TOKEN:-}" ]; then
  echo "Set GITHUB_TOKEN (repo scope) then re-run."
  exit 1
fi

cd /opt/trusted-news/trusted-news
git push "https://${GITHUB_USER:-harshalDharpure}:${GITHUB_TOKEN}@github.com/Newscontent/trusted-news.git" main
