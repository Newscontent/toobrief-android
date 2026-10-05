package com.prod.contentnews.core.auth

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class AndroidAuthRepository(
    private val firebaseAuth: FirebaseAuth,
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
