# iOS Google Sign-In (host wiring)

Kotlin side is ready via `IosAuthBridge` + `IosAuthRepository`.

To finish on device:

1. Add `GoogleService-Info.plist` to the `iosApp` target (Firebase project `trusted-news-6748e`).
2. Add SPM/CocoaPods: `FirebaseAuth`, `GoogleSignIn`.
3. In `iOSApp.swift` after `FirebaseApp.configure()`, register handlers on `IosAuthBridge.shared` / `IosAuthBridge.handlers` from Kotlin (expose a small `@objc`/`Kotlin` register function if needed).
4. Implement `presentGoogleSignIn` to show Google’s UI, then call `IosAuthBridge.completeGoogleSignIn(idToken:)`.

Until step 3, the Profile button shows a setup hint — Android Sign-In + account sync already works end-to-end.
