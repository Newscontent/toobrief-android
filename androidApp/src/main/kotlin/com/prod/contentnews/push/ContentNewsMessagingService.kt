package com.prod.contentnews.push

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.prod.contentnews.BuildConfig
import com.prod.contentnews.R

class ContentNewsMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        runCatching { PushTokenRegistrar.registerIfAvailable(applicationContext) }
            .onFailure { error -> Log.w(TAG, "Unable to schedule token registration", error) }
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
        // Post immediately: FCM only grants a short callback lifecycle.
        // The durable worker attaches the photo without delaying the alert.
        renderer.showBigPictureNotification(displayTitle, body, articleId, notificationId, null)
        val input = androidx.work.workDataOf(
            "title" to displayTitle, "body" to body, "articleId" to articleId,
            "notificationId" to notificationId, "imageUrl" to imageUrl,
            "receivedAtMillis" to System.currentTimeMillis(),
            "imageAlreadyAttached" to false,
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
