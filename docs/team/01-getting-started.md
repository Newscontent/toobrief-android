# 01 — Getting Started

## Prerequisites

| Tool | Version | Used for |
|------|---------|----------|
| **JDK** | 17+ | Gradle, Android builds |
| **Android Studio** | Latest stable | Android app development |
| **Git** | 2.x | Version control |
| **Docker Desktop** | Latest | Local backend (optional) |
| **GitHub account** | — | Access to `Newscontent/trusted-news` |

Windows developers: use Android Studio’s embedded JDK for builds. Command-line Gradle needs `JAVA_HOME` pointing at Android Studio’s `jbr` folder if `java` is not on PATH.

---

## Clone the repository

```bash
git clone https://github.com/Newscontent/trusted-news.git
cd trusted-news
```

SSH (if configured):

```bash
git clone git@github.com:Newscontent/trusted-news.git
cd trusted-news
```

**Default branch:** `main`

---

## First-time Android setup

### 1. Open in Android Studio

- **File → Open** → select the repo root (`trusted-news`)
- Wait for Gradle sync to finish

### 2. Build debug APK

```bash
# Windows
gradlew.bat :androidApp:assembleDebug

# macOS / Linux
./gradlew :androidApp:assembleDebug
```

Output: `androidApp/build/outputs/apk/debug/androidApp-debug.apk`

### 3. Run on device/emulator

- Select **androidApp** run configuration → Run ▶
- App talks to **production API** by default: `https://api.cubicalrants.cloud`

### 4. Optional — Firebase Crashlytics (local)

```bash
cp androidApp/google-services.json.example androidApp/google-services.json
# Replace with real file from Firebase Console (package: com.prod.contentnews)
```

Without this file, the app still builds; Crashlytics is disabled.

### 5. Optional — release signing (release builds only)

```bash
cp keystore.properties.example keystore.properties
# Edit paths/passwords; add release.keystore (never commit)
```

See [../GITHUB_SECRETS.md](../GITHUB_SECRETS.md) for CI signing.

---

## First-time backend setup (local Docker)

```bash
cd backend
cp .env.example .env
# Edit POSTGRES_PASSWORD in .env
```

**API only** (recommended — no port 80 conflict):

```bash
./deploy-api-only.sh
```

**Full stack** (includes optional Caddy HTTPS profile):

```bash
./deploy.sh
```

Verify:

```bash
curl http://127.0.0.1:8000/health
curl "http://127.0.0.1:8000/v1/feed?pageSize=3"
```

### Point Android emulator at local API

In `androidApp/build.gradle.kts`, temporarily set:

```kotlin
buildConfigField("String", "NEWS_API_BASE_URL", "\"http://10.0.2.2:8000\"")
```

`10.0.2.2` is the host machine from the Android emulator. Cleartext is allowed for this host in `androidApp/src/main/res/xml/network_security_config.xml`.

**Revert before merging to `main`** — production uses `https://api.cubicalrants.cloud`.

---

## What you should see on first launch

1. **Feed** — vertical swipe cards, newest first
2. **Pull down** — refresh; banner shows “X new stories” or “You’re up to date”
3. **Settings** — category filters, legal links
4. **Hacker News items** — headline + “link only” badge (no 60-word body)

---

## Next steps

- [02-architecture.md](02-architecture.md) — understand the system
- [05-testing.md](05-testing.md) — run the test suite
- [04-development-workflow.md](04-development-workflow.md) — branch & PR workflow
