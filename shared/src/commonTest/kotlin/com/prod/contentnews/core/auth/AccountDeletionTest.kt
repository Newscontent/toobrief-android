package com.prod.contentnews.core.auth

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AccountDeletionTest {
    @Test fun missingTokenCannotDeleteAnything() = runBlocking {
        val auth = FakeAuth(token = null)
        val result = deleteTooBriefAccount(auth, "device") { _, _ -> error("Must not call server") }
        assertFalse(result.isSuccess)
        assertTrue(auth.actions.isEmpty())
    }
    @Test fun serverFailurePreservesSignInIdentity() = runBlocking {
        val auth = FakeAuth()
        val result = deleteTooBriefAccount(auth, "device") { id, token ->
            assertEquals("device", id); assertEquals("valid-token", token); false
        }
        assertFalse(result.isSuccess)
        assertTrue(auth.actions.isEmpty())
    }
    @Test fun recentLoginFailureReportsPartialDeletion() = runBlocking {
        val auth = FakeAuth(identityResult = AuthResult(false, errorMessage = "Sign in again."))
        val result = deleteTooBriefAccount(auth, "device") { _, _ -> true }
        assertFalse(result.isSuccess)
        assertTrue(result.errorMessage!!.contains("synced data was removed"))
        assertEquals(listOf("delete:uid"), auth.actions)
    }
    @Test fun successfulDeletionUsesCapturedOwnerThenSignsOut() = runBlocking {
        val auth = FakeAuth()
        val result = deleteTooBriefAccount(auth, "device") { _, _ -> auth.actions += "server"; true }
        assertTrue(result.isSuccess)
        assertEquals(listOf("server", "delete:uid", "signOut"), auth.actions)
    }
    @Test fun accountSwitchBeforeRequestPreventsDeletion() = runBlocking {
        val auth = FakeAuth(switchWhenTokenRead = true)
        val result = deleteTooBriefAccount(auth, "device") { _, _ -> error("Must not call server") }
        assertFalse(result.isSuccess)
        assertTrue(auth.actions.isEmpty())
    }
}
private class FakeAuth(
    val token: String? = "valid-token",
    val identityResult: AuthResult = AuthResult(true),
    val switchWhenTokenRead: Boolean = false,
) : AuthRepository {
    var uid = "uid"
    val actions = mutableListOf<String>()
    override suspend fun signInWithGoogle(idToken: String) = AuthResult(true)
    override suspend fun signOut() { actions += "signOut" }
    override fun isUserSignedIn() = true
    override fun getAuthState(): Flow<AuthUser?> = flowOf(AuthUser(uid, null, null))
    override suspend fun getIdToken(forceRefresh: Boolean): String? {
        if (switchWhenTokenRead) uid = "another-user"
        return token
    }
    override suspend fun deleteSignedInIdentity(expectedUserId: String): AuthResult {
        actions += "delete:$expectedUserId"
        return identityResult
    }
}
