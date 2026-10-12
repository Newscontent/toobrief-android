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
            .ifBlank { data["article_id"].orEmpty() }
        val notificationId = data[PushIntents.EXTRA_NOTIFICATION_ID].orEmpty()
            .ifBlank { data["notification_id"].orEmpty() }
        val imageUrl = data["imageUrl"].orEmpty()
            .ifBlank { data["image_url"].orEmpty() }
            .ifBlank { data["image"].orEmpty() }
            .ifBlank { data["picture"].orEmpty() }
            .ifBlank { data["heroImageUrl"].orEmpty() }
            .ifBlank { message.notification?.imageUrl?.toString().orEmpty() }
        val displayTitle = title.ifBlank { getString(R.string.app_name) }
        if (NewsNotificationRenderer.wasRecentlyPosted(articleId, displayTitle, body)) return
        val renderer = NewsNotificationRenderer(applicationContext)
        // Prefer a hero bitmap on the first tray post so OEMs that delay WorkManager
        // still show BigPicture. Falls back to /v1/articles/{id}/image when URL is missing.
        val bitmap = renderer.downloadBitmap(imageUrl, articleId)
        if (bitmap == null) {
            Log.w(TAG, "Push without image bitmap articleId=$articleId urlBlank=${imageUrl.isBlank()}")
        }
        renderer.showBigPictureNotification(displayTitle, body, articleId, notificationId, bitmap)
        val input = androidx.work.workDataOf(
            "title" to displayTitle, "body" to body, "articleId" to articleId,
            "notificationId" to notificationId, "imageUrl" to imageUrl,
            "receivedAtMillis" to System.currentTimeMillis(),
            "imageAlreadyAttached" to (bitmap != null),
        )
        val work = androidx.work.OneTimeWorkRequestBuilder<NewsNotificationWorker>()
            .setInputData(input)
            .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 30, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        runCatching {
            androidx.work.WorkManager.getInstance(applicationContext).enqueueUniqueWork(
                "news-notification:${renderer.trayIdFor(articleId, displayTitle, body)}",
                // REPLACE so a later push with the same article can refresh the photo.
                androidx.work.ExistingWorkPolicy.REPLACE, work,
            )
        }.onFailure { Log.w(TAG, "Failed to schedule notification photo", it) }
    }

    private companion object { const val TAG = "TooBriefFCM" }
}
