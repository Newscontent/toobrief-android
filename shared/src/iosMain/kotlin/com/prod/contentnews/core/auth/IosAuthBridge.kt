package com.prod.contentnews.core.auth

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.Volatile

/**
 * Host (Swift) registers Google Sign-In + Firebase Auth handlers.
 * Until registered, sign-in returns a clear setup message.
 */
object IosAuthBridge {
    data class HostHandlers(
        val signInWithGoogleIdToken: suspend (String) -> AuthResult,
        val signOut: suspend () -> Unit,
        val isSignedIn: () -> Boolean,
        val currentUser: () -> AuthUser?,
        val getIdToken: suspend (Boolean) -> String?,
        /** Native UI should obtain a Google ID token then call [completeGoogleSignIn]. */
        val presentGoogleSignIn: (onResult: (AuthResult) -> Unit) -> Unit = {},
    )

    @Volatile
    var handlers: HostHandlers? = null

    private val authState = MutableStateFlow<AuthUser?>(null)

    fun publishAuthUser(user: AuthUser?) {
        authState.value = user
    }

    fun authStateFlow(): Flow<AuthUser?> = authState.asStateFlow()

    suspend fun completeGoogleSignIn(idToken: String): AuthResult {
        val host = handlers
            ?: return AuthResult(
                isSuccess = false,
                errorMessage = "Add GoogleService-Info.plist and register IosAuthBridge from Swift.",
            )
        val result = host.signInWithGoogleIdToken(idToken)
        if (result.isSuccess) {
            publishAuthUser(
                AuthUser(
                    uid = result.userId.orEmpty(),
                    displayName = result.displayName,
                    email = result.email,
                ),
            )
        }
        return result
    }
}
