package com.prod.contentnews.push

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull

/** Give each independent registration path time to succeed, then retry failures. */
internal suspend fun synchronizePushRegistration(
    timeoutMillis: Long = 60_000,
    registerDevice: suspend () -> Unit,
    synchronizeTopics: suspend () -> Unit,
) = supervisorScope {
    suspend fun attempt(name: String, operation: suspend () -> Unit): Result<Unit> = try {
        check(withTimeoutOrNull(timeoutMillis) { operation(); true } == true) {
            "$name timed out"
        }
        Result.success(Unit)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Result.failure(error)
    }
    val device = async { attempt("Device registration", registerDevice) }
    val topics = async { attempt("Topic subscription", synchronizeTopics) }
    val deviceResult = device.await()
    val topicResult = topics.await()
    deviceResult.getOrThrow()
    topicResult.getOrThrow()
}
