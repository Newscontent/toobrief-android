package com.prod.contentnews.core.auth

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class IosAuthRepository : AuthRepository {
    override suspend fun signInWithGoogle(idToken: String): AuthResult =
        AuthResult(
            isSuccess = false,
            errorMessage = "Google Sign-In is not available on iOS yet",
        )

    override suspend fun signOut() = Unit

    override fun isUserSignedIn(): Boolean = false

    override fun getAuthState(): Flow<AuthUser?> = flowOf(null)
}
