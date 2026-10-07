package com.prod.contentnews.core.auth

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class AndroidAuthRepository(
    private val firebaseAuth: FirebaseAuth,
    private val onSignedOut: suspend () -> Unit = {},
) : AuthRepository {

    override suspend fun signInWithGoogle(idToken: String): AuthResult {
        return try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = firebaseAuth.signInWithCredential(credential).await()
            AuthResult(
                isSuccess = true,
                userId = authResult.user?.uid,
                displayName = authResult.user?.displayName,
                email = authResult.user?.email,
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("GoogleSignIn", "Firebase credential sign-in failed", e)
            AuthResult(
                isSuccess = false,
                errorMessage = if (e is com.google.firebase.FirebaseNetworkException) {
                    "Could not connect to Google sign-in. Please try again."
                } else {
                    "Could not sign in with Google. Please update the app and try again."
                },
            )
        }
    }

    override suspend fun signOut() {
        firebaseAuth.signOut()
        onSignedOut()
    }

    override suspend fun deleteSignedInIdentity(expectedUserId: String): AuthResult {
        val user = firebaseAuth.currentUser
        if (user == null || user.uid != expectedUserId) {
            return AuthResult(false, errorMessage = "Your signed-in account changed. Please sign in again and retry.")
        }
        return try {
            user.delete().await()
            AuthResult(true)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException) {
            AuthResult(false, errorMessage = "Sign out and sign in again, then retry to finish deleting your account.")
        } catch (e: Exception) {
            AuthResult(false, errorMessage = "Check your connection and retry to finish deleting your account.")
        }
    }

    override fun isUserSignedIn(): Boolean = firebaseAuth.currentUser != null

    override suspend fun getIdToken(forceRefresh: Boolean): String? {
        val user = firebaseAuth.currentUser ?: return null
        return runCatching {
            user.getIdToken(forceRefresh).await()?.token?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    override fun getAuthState(): Flow<AuthUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val user = auth.currentUser
            if (user != null) {
                trySend(
                    AuthUser(
                        uid = user.uid,
                        displayName = user.displayName,
                        email = user.email,
                        photoUrl = user.photoUrl?.toString(),
                    ),
                )
            } else {
                trySend(null)
            }
        }
        firebaseAuth.addAuthStateListener(listener)
        awaitClose {
            firebaseAuth.removeAuthStateListener(listener)
        }
    }
}
