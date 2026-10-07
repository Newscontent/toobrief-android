package com.prod.contentnews.core.auth

import kotlinx.coroutines.flow.first

/** Clear owned server data before deleting the matching Firebase identity. */
suspend fun deleteTooBriefAccount(
    auth: AuthRepository,
    deviceId: String,
    deleteServerData: suspend (String, String) -> Boolean,
): AuthResult {
    val uid = auth.getAuthState().first()?.uid
        ?: return AuthResult(false, errorMessage = "Please sign in before deleting your account.")
    val token = auth.getIdToken(forceRefresh = true)
        ?: return AuthResult(false, errorMessage = "Please sign in again, then retry deletion.")
    if (auth.getAuthState().first()?.uid != uid) {
        return AuthResult(false, errorMessage = "Your signed-in account changed. Please retry.")
    }
    if (!deleteServerData(deviceId, token)) {
        return AuthResult(false, errorMessage = "Could not delete your account data. Check your connection and retry.")
    }
    val identity = auth.deleteSignedInIdentity(uid)
    if (!identity.isSuccess) {
        return AuthResult(false, errorMessage = "Your synced data was removed. " +
            (identity.errorMessage ?: "Sign in again and retry to finish deleting your account."))
    }
    auth.signOut()
    return AuthResult(true)
}
