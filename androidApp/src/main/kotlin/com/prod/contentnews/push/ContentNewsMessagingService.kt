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
        Log.d(TAG, "Push received from=${message.from} data=$data")
        val title = data["title"].orEmpty().ifBlank {
            message.notification?.title.orEmpty()
        }.trim().take(40)
        val body = data["body"].orEmpty().ifBlank {
            message.notification?.body.orEmpty()
        }.trim().take(120)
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
            val bitmap = if (imageUrl.isNotBlank()) downloadBitmap(imageUrl) else null
            showBigPictureNotification(
                title = title.ifBlank { getString(R.string.app_name) },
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
        val pendingIntent = PendingIntent.getActivity(
            this,
            trayRequestCode(articleId, notificationId),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val style =
            if (image != null) {
                NotificationCompat.BigPictureStyle()
                    .bigPicture(image)
                    .bigLargeIcon(null as Bitmap?)
                    .setSummaryText(body)
            } else {
                NotificationCompat.BigTextStyle().bigText(body)
            }
        val builder = NotificationCompat.Builder(this, PushIntents.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(style)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
        if (image != null) {
            builder.setLargeIcon(image)
        }
        // Prefer server notificationId so each push is a distinct tray entry
        // (articleId alone collapsed repeats of the same story).
        val trayId = when {
            notificationId.isNotBlank() -> notificationId.hashCode()
            articleId.isNotBlank() -> articleId.hashCode()
            else -> (title + body).hashCode()
        }
        runCatching {
            NotificationManagerCompat.from(this).notify(trayId, builder.build())
        }.onFailure { error ->
            Log.w(TAG, "Failed to post notification", error)
        }
    }

    private fun trayRequestCode(articleId: String, notificationId: String): Int {
        return when {
            notificationId.isNotBlank() -> notificationId.hashCode()
            articleId.isNotBlank() -> articleId.hashCode()
            else -> 0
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
        return runCatching {
            val connection = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 EyeNewzPush/1.0",
                )
                setRequestProperty("Accept", "image/jpeg,image/png,image/webp,image/*;q=0.8")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    Log.w(TAG, "Image HTTP $code for $imageUrl")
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
            Log.w(TAG, "Failed to download notification image: $imageUrl", error)
        }.getOrNull()
    }

    private companion object {
        const val TAG = "ContentNewsFCM"
    }
}
