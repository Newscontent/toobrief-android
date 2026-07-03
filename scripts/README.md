# VPS scripts

## GitHub auth (one-time setup)

Private repo requires a stored token on the VPS **once**. After that, `git pull` / `git push` work automatically.

```bash
ssh root@76.13.25.110
GITHUB_TOKEN=ghp_YOUR_TOKEN_HERE bash /opt/trusted-news/trusted-news/scripts/setup-github-auth.sh
```

Token: GitHub → **Settings → Developer settings → Personal access tokens → Generate (classic)** → check **`repo`**.

Stored at: `/root/.config/trusted-news/github.env` (chmod 600, never commit).

### Daily use

```bash
cd /opt/trusted-news/trusted-news
git pull origin main          # automatic auth
git push origin main          # automatic auth

# Or pull + push in one step:
bash scripts/sync-with-github.sh
```

## Deploy backend

**Automatic:** push `backend/**` changes to `main` on GitHub → **Actions → Deploy Backend** runs (uses `VPS_SSH_KEY` secret, no token on VPS needed for deploy).

**Manual:**

```bash
cd /opt/trusted-news/trusted-news/backend
docker compose up -d --build
```

## Database backup

```bash
bash /opt/trusted-news/trusted-news/backend/scripts/backup-postgres.sh
```

Cron: daily 3 AM UTC (already installed on VPS).
