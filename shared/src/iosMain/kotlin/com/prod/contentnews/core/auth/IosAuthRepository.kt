package com.prod.contentnews.core.auth

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class IosAuthRepository : AuthRepository {
    override suspend fun signInWithGoogle(idToken: String): AuthResult {
        return AuthResult(
            isSuccess = false,
            errorMessage = "Google Sign-In not implemented for iOS yet",
        )
    }

    override suspend fun signOut() {}

    override fun isUserSignedIn(): Boolean = false

    override fun getAuthState(): Flow<AuthUser?> = flowOf(null)
}