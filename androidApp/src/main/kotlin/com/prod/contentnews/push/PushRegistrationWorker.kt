package com.prod.contentnews.push

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException

/** Retry registration after transient network failures or process termination. */
class PushRegistrationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        PushTokenRegistrar.registerNow(applicationContext)
        Result.success()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Log.w("TooBriefFCM", "Notification registration failed; attempt=$runAttemptCount", error)
        if (runAttemptCount < 5) Result.retry() else Result.failure()
    }
}
