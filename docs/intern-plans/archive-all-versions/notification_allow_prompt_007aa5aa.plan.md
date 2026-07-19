---
name: Notification allow prompt
overview: The Allow notifications system dialog is already implemented and on GitHub main. New Android 13+ installs will see it on first open once they get the versionCode 3 Play Store build.
todos:
  - id: no-code
    content: No code changes — permission prompt already on main
    status: completed
  - id: ship-aab
    content: Upload versionCode 3 signed AAB to Play Store so new installs get the dialog
    status: completed
isProject: false
---

# Allow-notifications prompt on install

## Status: already done in code

[`MainActivity.kt`](androidApp/src/main/kotlin/com/prod/contentnews/MainActivity.kt) (on `main` / `8ae1971`) requests permission on first open:

```59:77:androidApp/src/main/kotlin/com/prod/contentnews/MainActivity.kt
        // After UI is ready: Android 13+ system dialog “Allow notifications?”
        window.decorView.post { maybeRequestNotificationPermission() }
    }
    // ...
    private fun maybeRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        // ...
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
```

- Manifest already declares `POST_NOTIFICATIONS`.
- On Allow, FCM token + `breaking` topic subscribe re-run via `PushTokenRegistrar`.
- Android 12 and older: no popup (notifications allowed by default).

No further app code changes are required for this behavior.

## What users need for it to appear

Play Store installs only show this after you upload **versionCode 3 / 1.1.1** (or newer) AAB and users install/update that build. The previous store build did not prompt.

## Ship checklist (you)

1. Build signed **release AAB** from current `main` with `google-services.json` for `trusted-news-6748e`.
2. Upload to Play Console → release.
3. Fresh-install from Play on an Android 13+ phone → first open should show **Allow notifications?**
4. Ensure production backend still has FCM configured (HTTP v1 / server key) so opted-in users can receive pushes after Allow.
