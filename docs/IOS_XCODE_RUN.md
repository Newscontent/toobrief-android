# Run TooBrief on iOS (Xcode)

The iOS app lives in **this repo** (`iosApp/` + `shared/`). It uses the same Compose UI and the same live API as Android: `https://api.toobrief.com`.

You **cannot** compile or run this from Windows. You need a Mac with Apple Silicon (M1/M2/M3/M4).

## For a teammate on a Mac (clone and run)

1. Install **Xcode** from the Mac App Store. Open it once and accept the license.
2. Install **JDK 17+** (Eclipse Temurin is fine) and **Android Studio** (Gradle still needs an Android SDK because `shared/` is a KMP module).
3. Clone **this** repo (not a separate iOS repo):

```bash
git clone https://github.com/Newscontent/toobrief-android.git
cd toobrief-android
git checkout main
chmod +x gradlew
java -version
```

4. Create `local.properties` in the **repo root**. Ask the repo owner for `NEWS_API_KEY` (same key as Android). Do not commit this file.

```
sdk.dir=/Users/YOUR_MAC_USERNAME/Library/Android/sdk
NEWS_API_BASE_URL=https://api.toobrief.com
NEWS_API_KEY=paste_the_key_here
```

5. Open **`iosApp/iosApp.xcodeproj`** in Xcode.
6. Scheme **iosApp**, destination an iPhone simulator (iOS 15+).
7. Select the **iosApp** target → **Signing & Capabilities** → Team (your Apple ID). Bundle ID: `com.prod.contentnews`.
8. Press **Run**. First build can take several minutes (Gradle downloads + compiles `Shared.framework`).

You should see TooBrief splash, then onboarding or the live feed. No backend or server changes are required.

## One-time Mac setup (if the project is already on disk)

1. Install **Xcode** from the Mac App Store. Open it once and accept the license.
2. Install **JDK 17 or newer** (Eclipse Temurin is fine). In Terminal: `java -version`.
3. Keep `iosApp/` next to `shared/` and `gradlew`.
4. In Terminal:

```bash
cd /path/to/Newscontent
chmod +x gradlew
```

5. Create or copy `local.properties` in the **repo root** (same file Android uses):

```
NEWS_API_BASE_URL=https://api.toobrief.com
NEWS_API_KEY=your_key_here
sdk.dir=/Users/YOU/Library/Android/sdk
```

Use the same `NEWS_API_KEY` as the Android app. Without it the API returns 401 and the feed is empty.

If you do not have the Android SDK on the Mac, install Android Studio (or at least the command-line SDK) so Gradle can still configure the `androidLibrary` target in `shared/`.

## Open and run

1. Open **`iosApp/iosApp.xcodeproj`** in Xcode. Do not open the Android Studio project for iOS.
2. Top bar: scheme **iosApp**, destination **iPhone 16** (or any iOS 15+ simulator).
3. Signing: select the **iosApp** target → **Signing & Capabilities** → Team (your Apple ID). Bundle ID is `com.prod.contentnews`. A free Apple ID is enough for simulator and your own iPhone.
4. Press **Run** (play). The first build downloads Gradle dependencies and compiles `Shared.framework`. That can take several minutes.
5. Simulator should show TooBrief splash, then onboarding or the live feed.

## Physical iPhone

1. Plug in the phone and tap **Trust**.
2. Xcode destination → your device.
3. Same Team as above. On the phone: **Settings → General → VPN & Device Management** → trust your developer certificate.
4. Run.

## If the build fails

| Problem | What to do |
|---------|------------|
| Kotlin / Gradle error | From the repo root run `./gradlew :shared:linkDebugFrameworkIosSimulatorArm64` and read the log. |
| Signing error | Pick a Team. Simulator works with Automatic signing. |
| Empty feed / 401 | `NEWS_API_KEY` missing in `local.properties`. The Xcode “Compile Kotlin” script copies it into `iosApp/Configuration/Secrets.xcconfig`. |
| Blank hero images | Check network; publisher CDNs sometimes block missing User-Agent (this app sends a browser UA). |
| Intel Mac | This project targets Apple Silicon simulators (`iosSimulatorArm64`) and real iPhones (`iosArm64`). Use an M1/M2/M3/M4 Mac. |
| `JAVA_HOME` not set | Xcode → Settings → Locations, or export `JAVA_HOME` in `~/.zshrc`. |

## What this first iOS build includes

Live feed, search, saved, article, settings, onboarding, Mind Fuel, images, hosted/YouTube video, share sheet, TTS, bookmarks, preferences that survive relaunch.

Not in this pass: Google Sign-In, push notifications, home-screen widget, TestFlight/App Store upload.

## Later: TestFlight

After the simulator build works, enroll in the [Apple Developer Program](https://developer.apple.com/programs/) ($99/year), then Xcode **Product → Archive → Distribute App → App Store Connect**.
