package com.prod.contentnews.push

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.prod.contentnews.BuildConfig
import com.prod.contentnews.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ContentNewsMessagingService : FirebaseMessagingService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        serviceScope.launch {
            runCatching {
                DeviceRegistration.register(
                    context = applicationContext,
                    apiBaseUrl = BuildConfig.NEWS_API_BASE_URL,
                    apiKey = BuildConfig.NEWS_API_KEY,
                    fcmToken = token,
                )
            }.onFailure { error ->
                Log.w(TAG, "Failed to register refreshed FCM token", error)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "Push received from=${message.from} data=$data")
        }
        val title = notificationHeadline(
            data["title"].orEmpty().ifBlank {
                message.notification?.title.orEmpty()
            },
        )
        val body = notificationHeadline(
            data["body"].orEmpty().ifBlank {
                message.notification?.body.orEmpty()
            },
        )
        if (title.isBlank() && body.isBlank()) {
            Log.w(TAG, "Ignoring empty FCM payload")
            return
        }
        val articleId = data[PushIntents.EXTRA_ARTICLE_ID].orEmpty()
        val notificationId = data[PushIntents.EXTRA_NOTIFICATION_ID].orEmpty()
        val imageUrl = data["imageUrl"].orEmpty()
        val displayTitle = title.ifBlank { getString(R.string.app_name) }
        if (NewsNotificationRenderer.wasRecentlyPosted(articleId, displayTitle, body)) return
        // Firebase's callback is short-lived: post text now and persist photo work.
        val renderer = NewsNotificationRenderer(applicationContext)
        renderer.showBigPictureNotification(displayTitle, body, articleId, notificationId, null)
        val input = androidx.work.workDataOf(
            "title" to displayTitle, "body" to body, "articleId" to articleId,
            "notificationId" to notificationId, "imageUrl" to imageUrl,
            "receivedAtMillis" to System.currentTimeMillis(),
        )
        val work = androidx.work.OneTimeWorkRequestBuilder<NewsNotificationWorker>()
            .setInputData(input)
            .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 30, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        runCatching {
            androidx.work.WorkManager.getInstance(applicationContext).enqueueUniqueWork(
                "news-notification:${renderer.trayIdFor(articleId, displayTitle, body)}",
                androidx.work.ExistingWorkPolicy.KEEP, work,
            )
        }.onFailure { Log.w(TAG, "Failed to schedule notification photo", it) }
    }

    private companion object { const val TAG = "ContentNewsFCM" }
}
