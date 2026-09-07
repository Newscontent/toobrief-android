package com.prod.contentnews.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.prod.contentnews.AndroidDependencyGraph
import com.prod.contentnews.BuildConfig
import com.prod.contentnews.MainActivity
import com.prod.contentnews.R
import com.prod.contentnews.util.SafeExternalUrl
import com.prod.contentnews.core.model.InboxNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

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
        serviceScope.launch {
            val inboxId = articleId.ifBlank { UUID.randomUUID().toString() }
            runCatching {
                AndroidDependencyGraph.getNotificationInbox(applicationContext).add(
                    InboxNotification(
                        id = inboxId,
                        title = title.ifBlank { getString(R.string.app_name) },
                        body = body,
                        articleId = articleId,
                        imageUrl = imageUrl,
                        receivedAtEpochMillis = System.currentTimeMillis(),
                        isRead = false,
                    ),
                )
            }.onFailure { error ->
                Log.w(TAG, "Failed to persist inbox notification", error)
            }
            val displayTitle = title.ifBlank { getString(R.string.app_name) }
            if (wasRecentlyPosted(articleId, displayTitle, body)) {
                Log.d(TAG, "Skipping duplicate tray notification articleId=$articleId")
                return@launch
            }
            val bitmap = if (imageUrl.isNotBlank()) downloadBitmap(imageUrl) else null
            showBigPictureNotification(
                title = displayTitle,
                body = body,
                articleId = articleId,
                notificationId = notificationId,
                image = bitmap,
            )
        }
    }

    private fun showBigPictureNotification(
        title: String,
        body: String,
        articleId: String,
        notificationId: String,
        image: Bitmap?,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "POST_NOTIFICATIONS not granted; skipping tray notification")
            return
        }
        ensureChannel()
        // Collapse by article (or title+body) so the same story replaces, not stacks.
        val trayId = trayIdFor(articleId, title, body)
        val requestCode = trayId
        val openPendingIntent = activityPendingIntent(
            articleId = articleId,
            notificationId = notificationId,
            requestCode = requestCode,
        )
        val bookmarkPendingIntent = bookmarkPendingIntent(
            articleId = articleId,
            trayId = trayId,
            requestCode = requestCode + 1,
        )
        val style =
            if (image != null) {
                NotificationCompat.BigPictureStyle()
                    .bigPicture(image)
                    .bigLargeIcon(null as Bitmap?)
                    .setBigContentTitle(title)
                    .setSummaryText(body.ifBlank { title })
            } else {
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(if (body.isBlank() || body == title) title else "$title\n\n$body")
            }
        val builder = NotificationCompat.Builder(this, PushIntents.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setContentTitle(title)
            .setContentText(body.ifBlank { title })
            .setStyle(style)
            .setContentIntent(openPendingIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(
                0,
                getString(R.string.notification_action_bookmark),
                bookmarkPendingIntent,
            )
            .addAction(
                0,
                getString(R.string.notification_action_open),
                openPendingIntent,
            )
        if (image != null) {
            builder.setLargeIcon(image)
        }
        runCatching {
            NotificationManagerCompat.from(this).notify(trayId, builder.build())
        }.onFailure { error ->
            Log.w(TAG, "Failed to post notification", error)
        }
    }

    private fun activityPendingIntent(
        articleId: String,
        notificationId: String,
        requestCode: Int,
    ): PendingIntent {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            action = PushIntents.ACTION_OPEN_ARTICLE
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (articleId.isNotBlank()) {
                putExtra(PushIntents.EXTRA_ARTICLE_ID, articleId)
            }
            if (notificationId.isNotBlank()) {
                putExtra(PushIntents.EXTRA_NOTIFICATION_ID, notificationId)
            }
        }
        return PendingIntent.getActivity(
            this,
            requestCode,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun bookmarkPendingIntent(
        articleId: String,
        trayId: Int,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(this, NotificationActionReceiver::class.java).apply {
            action = PushIntents.ACTION_BOOKMARK_ARTICLE
            putExtra(PushIntents.EXTRA_ARTICLE_ID, articleId)
            putExtra(PushIntents.EXTRA_TRAY_ID, trayId)
        }
        return PendingIntent.getBroadcast(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun trayIdFor(articleId: String, title: String, body: String): Int {
        return when {
            articleId.isNotBlank() -> articleId.hashCode()
            else -> (title + body).hashCode()
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(PushIntents.CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                PushIntents.CHANNEL_ID,
                PushIntents.CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Breaking news alerts"
            },
        )
    }

    private fun downloadBitmap(imageUrl: String): Bitmap? {
        val safeUrl = SafeExternalUrl.sanitizeMedia(imageUrl) ?: return null
        return runCatching {
            val connection = (URL(safeUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 TooBriefPush/1.0",
                )
                setRequestProperty("Accept", "image/jpeg,image/png,image/webp,image/*;q=0.8")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    Log.w(TAG, "Image HTTP $code for push image")
                    return@runCatching null
                }
                connection.inputStream.use { stream ->
                    val bytes = stream.readBytes()
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            } finally {
                connection.disconnect()
            }
        }.onFailure { error ->
            Log.w(TAG, "Failed to download notification image", error)
        }.getOrNull()
    }

    private companion object {
        const val TAG = "ContentNewsFCM"
        const val DEDUP_WINDOW_MS = 5 * 60 * 1000L
        private val recentlyPosted = java.util.concurrent.ConcurrentHashMap<String, Long>()

        private fun wasRecentlyPosted(articleId: String, title: String, body: String): Boolean {
            val key = articleId.ifBlank { "$title\n$body" }.ifBlank { return false }
            val now = System.currentTimeMillis()
            val previous = recentlyPosted[key]
            if (previous != null && now - previous < DEDUP_WINDOW_MS) {
                return true
            }
            recentlyPosted[key] = now
            recentlyPosted.entries.removeIf { now - it.value >= DEDUP_WINDOW_MS }
            return false
        }
    }
}
