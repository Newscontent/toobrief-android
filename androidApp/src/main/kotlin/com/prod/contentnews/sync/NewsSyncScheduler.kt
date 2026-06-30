package com.prod.contentnews.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

interface NewsSyncScheduler {
    fun schedulePeriodicSync()
}

class WorkManagerNewsSyncScheduler(
    context: Context,
) : NewsSyncScheduler {
    private val workManager = WorkManager.getInstance(context.applicationContext)

    override fun schedulePeriodicSync() {
        val request = PeriodicWorkRequestBuilder<RefreshNewsWorker>(
            repeatInterval = 6,
            repeatIntervalTimeUnit = TimeUnit.HOURS,
        )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .setRequiresBatteryNotLow(true)
                    .setRequiresStorageNotLow(true)
                    .build(),
            )
            .build()

        workManager.enqueueUniquePeriodicWork(
            PERIODIC_SYNC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    private companion object {
        const val PERIODIC_SYNC_WORK_NAME = "trusted_news_periodic_sync"
    }
}
