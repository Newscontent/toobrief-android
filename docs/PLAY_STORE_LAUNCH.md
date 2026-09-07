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
CADDY_EMAIL=admin@toobrief.com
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
certbot --nginx -d api.toobrief.com
```

Verify: `curl https://api.toobrief.com/health`

---

## PART B — Legal pages (15 min)

Upload to toobrief.com (map each HTML file to the path; nginx/Caddy rewrite without `.html` if needed):

| File | URL |
|------|-----|
| `docs/privacy-policy.html` | https://toobrief.com/privacy |
| `docs/terms-of-service.html` | https://toobrief.com/terms |
| `docs/copyright-and-takedown.html` | https://toobrief.com/copyright |
| `docs/grievance-officer.html` | https://toobrief.com/grievance |
| `docs/content-guidelines.html` | https://toobrief.com/content |
| `docs/disclaimer.html` | https://toobrief.com/disclaimer |

**Play Console:** Privacy policy URL = `https://toobrief.com/privacy`.

**Play listing short description (news aggregator, not “we own the news”):**  
`60-word news briefs with source name. Open the original publisher for the full story.`

**Play listing full description must include:** we summarise and link out; publishers own original articles; not affiliated with named publishers.

**Before production:** put a real person name + registered office on `docs/grievance-officer.html` (IT Rules). Create mailboxes `legal@`, `privacy@`, `grievance@` toobrief.com.

---

## PART C — Android release build (30 min)

1. `androidApp/google-services.json` (package `com.prod.contentnews`)
2. Create `release.keystore` + `keystore.properties`
3. Build: `.\gradlew.bat :androidApp:bundleRelease`
4. Output: `androidApp\build\outputs\bundle\release\androidApp-release.aab`

### Google Sign-In (Firebase) — required for Profile “Sign in with Google”

1. Firebase Console → Authentication → Sign-in method → enable **Google**
2. Project settings → Your Android app (`com.prod.contentnews`) → add **all** of these SHA-1 fingerprints:
   - Debug keystore SHA-1 (`~/.android/debug.keystore`, password `android`)
   - Play Console → Setup → App integrity → **App signing key certificate** SHA-1  
     (this is what Play Store installs use — missing this is the #1 “Sign in not working” cause)
   - Upload key SHA-1 if different from App signing
3. Download fresh `google-services.json` into `androidApp/google-services.json`  
   (must include a Web client with `"client_type": 3` so `default_web_client_id` is generated)
4. Rebuild / reinstall the app after placing the file

**Quick check:** Debug builds use your debug SHA (already registered if local sign-in works). Play/internal-test builds use the **App signing** SHA — add that fingerprint or Sign-In fails with developer error (status 10).

Until that is configured, release builds hide the long developer error and show “Sign-in coming soon”.

---

## PART D — Play Console

**Short description:** Mind Fuel for India — AI, careers & current affairs in 60 seconds.

**Privacy URL:** https://toobrief.com/privacy

**Data safety:** Crash logs (Crashlytics), cached articles on device, no account, no data sold.

**Store creatives checklist:** [STORE_LISTING_CREATIVES.md](STORE_LISTING_CREATIVES.md)

Upload AAB → Production or Closed testing → Start rollout.

See full steps in this file sections A–D above.
