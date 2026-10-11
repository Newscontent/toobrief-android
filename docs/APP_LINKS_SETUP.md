# Android App Links (Digital Asset Links)

TooBrief package: **`com.prod.contentnews`**

Manifest intent filters for `https://toobrief.com/a/...` and `https://www.toobrief.com/a/...` with `android:autoVerify="true"` are already in [`androidApp/src/main/AndroidManifest.xml`](../androidApp/src/main/AndroidManifest.xml).

## 1. Get SHA-256 fingerprints

### Play Store installs (required)

1. Open [Play Console](https://play.google.com/console) → your app  
2. **Setup → App integrity → App signing**  
3. Copy **SHA-256 certificate fingerprint** (App signing key)  
4. Also copy **Upload key** SHA-256 if listed (optional but useful)

### Local debug builds (optional)

```bash
keytool -list -v -keystore %USERPROFILE%\.android\debug.keystore -alias androiddebugkey -storepass android -keypass android
```

Copy the `SHA256:` line (colons kept or removed — both usually work; Google’s examples use colons).

## 2. Edit `assetlinks.json`

File in repo: [`docs/website/.well-known/assetlinks.json`](.well-known/assetlinks.json)

Replace placeholders:

```json
[
  {
    "relation": ["delegate_permission/common.handle_all_urls"],
    "target": {
      "namespace": "android_app",
      "package_name": "com.prod.contentnews",
      "sha256_cert_fingerprints": [
        "AA:BB:CC:...your Play App signing SHA-256...",
        "DD:EE:FF:...optional upload or debug SHA-256..."
      ]
    }
  }
]
```

Remove unused fingerprint entries; keep at least the **Play App signing** one for production.

## 3. Upload to the website

Serve the file at **exactly**:

- `https://toobrief.com/.well-known/assetlinks.json`
- Prefer also `https://www.toobrief.com/.well-known/assetlinks.json` (or redirect `www` → apex and host once)
- Also `https://tech.toobrief.com/.well-known/assetlinks.json` for `/story/{id}` App Links.

Requirements:

- HTTPS  
- HTTP `200`  
- `Content-Type: application/json` (no login wall, no HTML error page)  
- No extra path / rename  

If the site is static (Caddy / nginx / Cloudflare Pages), copy the `.well-known` folder from `docs/website/` to the site root.

Example nginx snippet:

```nginx
location = /.well-known/assetlinks.json {
  default_type application/json;
  add_header Cache-Control "public, max-age=3600";
}
```

## 4. Verify

1. Open:  
   `https://digitalassetlinks.googleapis.com/v1/statements:list?source.web.site=https://toobrief.com&relation=delegate_permission/common.handle_all_urls`
2. Confirm your package and fingerprint appear.
3. On a device with the **release** (or matching-cert) build installed:

```bash
adb shell pm get-app-links com.prod.contentnews
```

Look for `toobrief.com` and `tech.toobrief.com` → **verified**.

4. Test a link (with app installed):

```text
https://toobrief.com/a/SOME_ARTICLE_ID?ref=test
```

It should open TooBrief, not Chrome (or offer “Open with TooBrief” as default).

Re-verify after install if needed:

```bash
adb shell pm verify-app-links --re-verify com.prod.contentnews
```

## Notes

- Custom scheme **`toobrief://a/...`** works without Digital Asset Links.  
- Legacy scheme `eyenewz://a/...` and `*.eyenewz.com` HTTPS hosts remain accepted for one release (compatibility).  
- HTTPS App Links need this file + matching signing cert.  
- Share URLs already use `https://toobrief.com/a/{id}?ref=...`.  
- Canonical website hosting (including `.well-known/`) is [toobrief-website](https://github.com/Newscontent/toobrief-website); `docs/website/` here is a reference copy.
