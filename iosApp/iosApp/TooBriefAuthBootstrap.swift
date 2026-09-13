import Foundation
import Shared

/// Register from `iOSApp.swift` after FirebaseApp.configure() once GoogleService-Info.plist
/// and Google Sign-In SDK are added to the Xcode target.
enum TooBriefAuthBootstrap {
    static func registerFirebaseGoogleAuth(
        signInWithIdToken: @escaping (String, @escaping (AuthResult) -> Void) -> Void,
        signOut: @escaping () -> Void,
        isSignedIn: @escaping () -> Bool,
        currentUser: @escaping () -> AuthUser?,
        getIdToken: @escaping (Bool, @escaping (String?) -> Void) -> Void,
        presentGoogleSignIn: @escaping (@escaping (AuthResult) -> Void) -> Void
    ) {
        // Kotlin bridge expects suspend handlers — host uses completion wrappers via
        // a thin Kotlin facade when Firebase iOS SDK is linked. Until then the Compose
        // button shows the setup hint from IosAuthBridge.handlers == null.
        _ = signInWithIdToken
        _ = signOut
        _ = isSignedIn
        _ = currentUser
        _ = getIdToken
        _ = presentGoogleSignIn
    }
}
