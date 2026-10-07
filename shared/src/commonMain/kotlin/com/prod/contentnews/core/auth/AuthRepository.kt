package com.prod.contentnews.core.auth

import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    suspend fun signInWithGoogle(idToken: String): AuthResult
    suspend fun signOut()
    fun isUserSignedIn(): Boolean
    fun getAuthState(): Flow<AuthUser?>

    /**
     * Fresh Firebase ID token for privileged API calls (referrals).
     * Null when signed out or unavailable (iOS stub / missing Firebase).
     */
    suspend fun getIdToken(forceRefresh: Boolean = false): String? = null

    suspend fun deleteSignedInIdentity(expectedUserId: String): AuthResult =
        AuthResult(false, errorMessage = "Account deletion is unavailable on this device.")
}

data class AuthUser(
    val uid: String,
    val displayName: String?,
    val email: String?,
    val photoUrl: String? = null,
)

data class AuthResult(
    val isSuccess: Boolean,
    val userId: String? = null,
    val displayName: String? = null,
    val email: String? = null,
    val errorMessage: String? = null,
)
