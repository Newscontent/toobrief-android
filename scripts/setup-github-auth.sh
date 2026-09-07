#!/usr/bin/env bash
# ONE-TIME setup: store GitHub token on VPS so git pull/push works forever.
#
# Usage (run once on VPS):
#   GITHUB_TOKEN=ghp_your_token_here bash scripts/setup-github-auth.sh
#
# Optional:
#   GITHUB_USER=your_github_username
#
set -euo pipefail

REPO_DIR="/opt/trusted-news/trusted-news"
CREDENTIALS_DIR="/root/.config/trusted-news"
CREDENTIALS_FILE="${CREDENTIALS_DIR}/github.env"
HELPER="${REPO_DIR}/scripts/git-credential-trusted-news"

if [ -z "${GITHUB_TOKEN:-}" ]; then
  echo "ERROR: Set GITHUB_TOKEN (GitHub → Settings → Developer settings → Personal access token, scope: repo)"
  echo ""
  echo "  GITHUB_TOKEN=ghp_xxxx bash ${REPO_DIR}/scripts/setup-github-auth.sh"
  exit 1
fi

GITHUB_USER="${GITHUB_USER:-harshalDharpure}"

mkdir -p "$CREDENTIALS_DIR"
chmod 700 "$CREDENTIALS_DIR"

cat > "$CREDENTIALS_FILE" <<EOF
GITHUB_USER=${GITHUB_USER}
GITHUB_TOKEN=${GITHUB_TOKEN}
EOF
chmod 600 "$CREDENTIALS_FILE"

chmod +x "$HELPER"

cd "$REPO_DIR"
git config pull.rebase false
git remote set-url origin "https://github.com/Newscontent/toobrief-android.git"
git config credential.helper "$HELPER"
git config credential.useHttpPath true

echo "Testing GitHub access..."
git fetch origin main
git ls-remote --heads origin main

echo ""
echo "SUCCESS — GitHub auth saved to ${CREDENTIALS_FILE}"
echo "From now on, on this VPS:"
echo "  cd ${REPO_DIR} && git pull origin main"
echo "  cd ${REPO_DIR} && git push origin main"
echo ""
echo "Deploy via GitHub Actions still runs automatically when you push backend/ changes to main."
