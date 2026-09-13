package com.prod.contentnews.core.auth

import kotlinx.coroutines.flow.Flow

class IosAuthRepository : AuthRepository {
    override suspend fun signInWithGoogle(idToken: String): AuthResult =
        IosAuthBridge.completeGoogleSignIn(idToken)

    override suspend fun signOut() {
        IosAuthBridge.handlers?.signOut?.invoke()
        IosAuthBridge.publishAuthUser(null)
    }

    override fun isUserSignedIn(): Boolean =
        IosAuthBridge.handlers?.isSignedIn?.invoke() == true ||
            IosAuthBridge.handlers?.currentUser?.invoke() != null

    override fun getAuthState(): Flow<AuthUser?> = IosAuthBridge.authStateFlow()

    override suspend fun getIdToken(forceRefresh: Boolean): String? =
        IosAuthBridge.handlers?.getIdToken?.invoke(forceRefresh)
}
