package com.prod.contentnews.push

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class PushRegistrationSyncTest {
    @Test fun workerCancellationCancelsPendingRegistration() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val job = launch {
            synchronizePushRegistration(
                registerDevice = { started.complete(Unit); awaitCancellation() },
                synchronizeTopics = { awaitCancellation() },
            )
        }
        started.await()
        job.cancelAndJoin()
        assertTrue(job.isCancelled)
    }

    @Test fun deviceRegistrationRunsWhileTopicSubscriptionIsPending() = runBlocking {
        val registered = CompletableDeferred<Unit>()
        synchronizePushRegistration(
            timeoutMillis = 2_000,
            registerDevice = { registered.complete(Unit) },
            synchronizeTopics = { registered.await() },
        )
        assertTrue(registered.isCompleted)
    }

    @Test fun failedApiDoesNotPreventTopicEnrollment() = runBlocking {
        var subscribed = false
        val result = runCatching {
            synchronizePushRegistration(
                registerDevice = { error("HTTP 503") },
                synchronizeTopics = { subscribed = true },
            )
        }
        assertTrue(subscribed)
        assertTrue(result.isFailure)
    }

    @Test fun stalledTopicTaskReturnsFailureForWorkerRetry() = runBlocking {
        var registered = false
        val result = runCatching {
            synchronizePushRegistration(
                timeoutMillis = 100,
                registerDevice = { registered = true },
                synchronizeTopics = { awaitCancellation() },
            )
        }
        assertTrue(registered)
        assertTrue(result.exceptionOrNull()?.message == "Topic subscription timed out")
    }
}
