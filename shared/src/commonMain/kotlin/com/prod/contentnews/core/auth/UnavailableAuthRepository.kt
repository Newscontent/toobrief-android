package com.prod.contentnews.core.auth

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class UnavailableAuthRepository(
    private val reason: String = "Google sign-in is temporarily unavailable. Please update the app and try again.",
) : AuthRepository {
    override suspend fun signInWithGoogle(idToken: String): AuthResult =
        AuthResult(isSuccess = false, errorMessage = reason)

    override suspend fun signOut() = Unit

    override fun isUserSignedIn(): Boolean = false

    override fun getAuthState(): Flow<AuthUser?> = flowOf(null)
}
