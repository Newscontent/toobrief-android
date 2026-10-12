package com.prod.contentnews.push

import android.app.NotificationManager
import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.prod.contentnews.AndroidDependencyGraph
import com.prod.contentnews.core.model.InboxNotification
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Persists inbox delivery and finishes photos even after the FCM service exits. */
class NewsNotificationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val title = inputData.getString("title").orEmpty()
        val body = inputData.getString("body").orEmpty()
        val articleId = inputData.getString("articleId").orEmpty()
        val notificationId = inputData.getString("notificationId").orEmpty()
        val imageUrl = inputData.getString("imageUrl").orEmpty()
        if (runAttemptCount == 0) {
            runCatching {
                AndroidDependencyGraph.getNotificationInbox(applicationContext).add(
                    InboxNotification(
                        id = articleId.ifBlank { id.toString() }, title = title, body = body,
                        articleId = articleId, imageUrl = imageUrl,
                        receivedAtEpochMillis = inputData.getLong("receivedAtMillis", System.currentTimeMillis()),
                        isRead = false,
                    ),
                )
            }.onFailure { Log.w("NewsNotificationWorker", "Inbox delivery failed", it) }
        }
        val alreadyAttached = inputData.getBoolean("imageAlreadyAttached", false)
        // Retry photo attach when first post had no bitmap — even if imageUrl was blank,
        // articleId can still resolve via the API image proxy.
        if (alreadyAttached || (imageUrl.isBlank() && articleId.isBlank())) {
            return@withContext Result.success()
        }
        val renderer = NewsNotificationRenderer(applicationContext)
        val trayId = renderer.trayIdFor(articleId, title, body)
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        fun stillVisible() = manager?.activeNotifications?.any { it.id == trayId } == true
        // Opening or dismissing a story must never resurrect its notification.
        if (!stillVisible()) return@withContext Result.success()
        val bitmap = renderer.downloadBitmap(imageUrl, articleId)
        if (bitmap == null) {
            return@withContext if (runAttemptCount < 3) Result.retry() else Result.success()
        }
        if (stillVisible()) {
            renderer.showBigPictureNotification(title, body, articleId, notificationId, bitmap)
        }
        Result.success()
    }
}
