# Play Store launch — today checklist

Follow in order. Target: **Production** or **Closed testing** on Google Play.

---

## PART A — VPS backend (30–60 min)

### 1. DNS
Add at your domain panel:

| Type | Name | Value |
|------|------|-------|
| A | api | 76.13.25.110 |

### 2. Deploy API (no port 80 conflict)
```bash
ssh root@76.13.25.110
cd /opt/trusted-news/trusted-news/backend

nano .env
```
```env
POSTGRES_PASSWORD=YourStrongPassword123!
INGEST_INTERVAL_MINUTES=30
CADDY_EMAIL=admin@eyenewz.com
```

```bash
chmod +x deploy-api-only.sh
./deploy-api-only.sh

curl http://127.0.0.1:8000/health
curl "http://127.0.0.1:8000/v1/feed?pageSize=3"
ufw allow 8000/tcp
```

### 3. HTTPS (required for Play Store)
If nginx already uses port 80:
```bash
# Use backend/nginx-api.conf.example
nginx -t && systemctl reload nginx
certbot --nginx -d api.eyenewz.com
```

Verify: `curl https://api.eyenewz.com/health`

---

## PART B — Legal pages (15 min)

Upload to eyenewz.com:

| File | URL |
|------|-----|
| `docs/privacy-policy.html` | https://eyenewz.com/privacy |
| `docs/terms-of-service.html` | https://eyenewz.com/terms |

---

## PART C — Android release build (30 min)

1. `androidApp/google-services.json` (package `com.prod.contentnews`)
2. Create `release.keystore` + `keystore.properties`
3. Build: `.\gradlew.bat :androidApp:bundleRelease`
4. Output: `androidApp\build\outputs\bundle\release\androidApp-release.aab`

### Google Sign-In (Firebase) — required for Profile “Sign in with Google”

1. Firebase Console → Authentication → Sign-in method → enable **Google**
2. Project settings → Your Android app (`com.prod.contentnews`) → add:
   - Debug keystore SHA-1
   - Play Console **App signing** SHA-1 (and upload key SHA-1 if different)
3. Download fresh `google-services.json` into `androidApp/google-services.json`  
   (must include a Web client with `"client_type": 3` so `default_web_client_id` is generated)
4. Rebuild the app after placing the file

Until that is configured, release builds hide the long developer error and show “Sign-in coming soon”.

---

## PART D — Play Console

**Short description:** Concise trusted tech news. Read summaries, open sources, finish in 5 minutes.

**Privacy URL:** https://eyenewz.com/privacy

**Data safety:** Crash logs (Crashlytics), cached articles on device, no account, no data sold.

Upload AAB → Production or Closed testing → Start rollout.

See full steps in this file sections A–D above.
