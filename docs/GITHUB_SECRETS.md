# GitHub Actions secrets — `toobrief-android`

Add these in **GitHub → Newscontent/toobrief-android → Settings → Secrets and variables → Actions**.

## Backend VPS deploy — moved

VPS SSH secrets (`VPS_HOST`, `VPS_USER`, `VPS_SSH_KEY`) and production API deploy belong on **[toobrief-backend](https://github.com/Newscontent/toobrief-backend)**, not this repo. The local `deploy-backend.yml` workflow is a no-op.

## Android release (`android-ci.yml` on tag `v*`)

| Secret | How to create |
|--------|----------------|
| `RELEASE_KEYSTORE_BASE64` | `base64 -w0 release.keystore` (Linux) or `[Convert]::ToBase64String([IO.File]::ReadAllBytes("release.keystore"))` (PowerShell) |
| `KEYSTORE_PASSWORD` | Keystore password you chose |
| `KEY_ALIAS` | `trustednews` |
| `KEY_PASSWORD` | Key password you chose |

Generate keystore once:
```bash
keytool -genkeypair -v -keystore release.keystore -alias trustednews -keyalg RSA -keysize 2048 -validity 10000
```

Never commit `release.keystore` or `keystore.properties`.

## Firebase Crashlytics (optional but recommended for release)

1. [Firebase Console](https://console.firebase.google.com/) → Add Android app → package `com.prod.contentnews`
2. Download `google-services.json` → place in `androidApp/google-services.json` (do not commit)
3. Enable Crashlytics in Firebase
4. Base64-encode for CI:
   ```bash
   base64 -w0 androidApp/google-services.json
   ```
5. Add GitHub secret `GOOGLE_SERVICES_JSON` with that value

Local release builds need the file on disk; CI decodes it from the secret.
