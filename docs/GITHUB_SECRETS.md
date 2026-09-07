# GitHub Actions secrets for trusted-news

Add these in **GitHub → Newscontent/toobrief-android → Settings → Secrets and variables → Actions**.

## VPS deploy (`deploy-backend.yml`)

| Secret | Value |
|--------|-------|
| `VPS_HOST` | `76.13.25.110` |
| `VPS_USER` | `root` |
| `VPS_SSH_KEY` | Private key that can SSH to the VPS as root |

### Generate a deploy key (on your PC)

```bash
ssh-keygen -t ed25519 -f trusted-news-deploy -N "" -C "github-actions-trusted-news"
```

1. Add the **public** key to the VPS:
   ```bash
   ssh root@76.13.25.110 "mkdir -p ~/.ssh && cat >> ~/.ssh/authorized_keys" < trusted-news-deploy.pub
   ```
2. Add the **private** key contents to GitHub secret `VPS_SSH_KEY` (entire file including `BEGIN`/`END` lines).

Test deploy manually: **Actions → Deploy Backend → Run workflow**.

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
