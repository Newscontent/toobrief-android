package com.prod.contentnews.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.prod.contentnews.ContentNewsApplication

class RefreshNewsWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result =
        runCatching {
            ContentNewsApplication.from(applicationContext)
                .appContainer
                .dependencies
                .refreshNews(com.prod.contentnews.core.domain.FeedQuery(replaceLocalFeed = false, maxUnseenPages = 1))
            Result.success()
        }.getOrElse {
            Result.retry()
        }
}
