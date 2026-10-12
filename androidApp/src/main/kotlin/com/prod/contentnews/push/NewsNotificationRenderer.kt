package com.prod.contentnews.push

import android.content.Context
import android.content.ContextWrapper
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.prod.contentnews.BuildConfig
import com.prod.contentnews.MainActivity
import com.prod.contentnews.R
import com.prod.contentnews.util.SafeExternalUrl
import java.net.HttpURLConnection
import java.net.URL

internal class NewsNotificationRenderer(context: Context) : ContextWrapper(context) {
    fun showBigPictureNotification(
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
        // Hide tray body when it just restates the title (truncated/punctuated).
        val displayBody = distinctTrayBody(title, body)
        val style =
            if (image != null) {
                NotificationCompat.BigPictureStyle()
                    .bigPicture(image)
                    .bigLargeIcon(null as Bitmap?)
                    .setBigContentTitle(title)
                    .setSummaryText(displayBody)
                    .also { pictureStyle ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            pictureStyle.showBigPictureWhenCollapsed(true)
                        }
                    }
            } else {
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(displayBody)
            }
        val builder = NotificationCompat.Builder(this, PushIntents.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setContentTitle(title)
            .setContentText(displayBody)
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
            // Square thumb for collapsed tray; full picture shows when expanded.
            builder.setLargeIcon(squareThumb(image))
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
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_NEW_TASK
            if (articleId.isNotBlank()) {
                putExtra(PushIntents.EXTRA_ARTICLE_ID, articleId)
                // Explicit deep-link URI survives OEM PendingIntent rewriting better than extras alone.
                data = Uri.parse("toobrief://a/$articleId")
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

    fun trayIdFor(articleId: String, title: String, body: String): Int {
        return when {
            articleId.isNotBlank() -> articleId.hashCode()
            else -> (title + body).hashCode()
        }
    }

    private fun distinctTrayBody(title: String, body: String): String {
        val cleanedBody = body.trim()
        if (cleanedBody.isEmpty()) return ""
        fun normalize(value: String): String =
            value.lowercase()
                .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        val a = normalize(title)
        val b = normalize(cleanedBody)
        if (a.isEmpty() || b.isEmpty()) return ""
        if (a == b || a.startsWith(b) || b.startsWith(a)) return ""
        return cleanedBody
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

    fun downloadBitmap(imageUrl: String, articleId: String = ""): Bitmap? {
        val candidates = pushImageUrlCandidates(imageUrl, articleId)
        if (candidates.isEmpty()) {
            Log.w(TAG, "No safe image candidates for push (urlBlank=${imageUrl.isBlank()} articleId=$articleId)")
            return null
        }
        for (candidate in candidates) {
            decodeRemoteBitmap(candidate)?.let { return it }
        }
        Log.w(TAG, "All ${candidates.size} push image candidates failed")
        return null
    }

    /**
     * Prefer JPEG from our API (OEM BitmapFactory is flaky on CloudFront WebP),
     * then hosted hero / payload URL, then CDN fallbacks.
     */
    private fun pushImageUrlCandidates(imageUrl: String, articleId: String = ""): List<String> {
        val out = linkedSetOf<String>()
        val trimmed = imageUrl.trim()
        val apiBase = BuildConfig.NEWS_API_BASE_URL.trimEnd('/')
        val heroId = articleId.trim().ifBlank {
            Regex("""/heroes/([a-fA-F0-9]{16,})\.""", RegexOption.IGNORE_CASE)
                .find(trimmed)
                ?.groupValues
                ?.getOrNull(1)
                .orEmpty()
        }.ifBlank {
            Regex("""/articles/([a-fA-F0-9-]{8,})/image""")
                .find(trimmed)
                ?.groupValues
                ?.getOrNull(1)
                .orEmpty()
        }
        if (heroId.isNotBlank() && apiBase.isNotBlank()) {
            SafeExternalUrl.sanitizeMedia(
                "$apiBase/v1/articles/$heroId/image?w=1200&fmt=jpeg",
            )?.let { out.add(it) }
            SafeExternalUrl.sanitizeMedia(
                "$apiBase/v1/articles/$heroId/image?w=800&fmt=jpeg",
            )?.let { out.add(it) }
        }
        SafeExternalUrl.sanitizeMedia(trimmed)?.let { out.add(it) }
        if (trimmed.startsWith("/heroes/") && apiBase.isNotBlank()) {
            SafeExternalUrl.sanitizeMedia(
                apiBase.replace("api.", "cdn.").trimEnd('/') + trimmed,
            )?.let { out.add(it) }
            SafeExternalUrl.sanitizeMedia("https://cdn.toobrief.com$trimmed")?.let { out.add(it) }
        }
        return out.toList()
    }

    private fun squareThumb(source: Bitmap, size: Int = 256): Bitmap {
        val edge = minOf(source.width, source.height).coerceAtLeast(1)
        val x = ((source.width - edge) / 2).coerceAtLeast(0)
        val y = ((source.height - edge) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(source, x, y, edge, edge)
        return if (edge == size) cropped else Bitmap.createScaledBitmap(cropped, size, size, true)
    }

    private fun decodeRemoteBitmap(safeUrl: String): Bitmap? {
        return runCatching {
            val connection = (URL(safeUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 10_000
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
                    val output = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = stream.read(buffer)
                        if (count < 0) break
                        if (output.size() + count > 3 * 1024 * 1024) return@runCatching null
                        output.write(buffer, 0, count)
                    }
                    val bytes = output.toByteArray()
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                    val options = BitmapFactory.Options()
                    while (maxOf(bounds.outWidth, bounds.outHeight) / options.inSampleSize > 1200) {
                        options.inSampleSize *= 2
                    }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                }
            } finally {
                connection.disconnect()
            }
        }.onFailure { error ->
            Log.w(TAG, "Failed to download notification image", error)
        }.getOrNull()
    }

    companion object {
        const val TAG = "TooBriefFCM"
        const val DEDUP_WINDOW_MS = 5 * 60 * 1000L
        private val recentlyPosted = java.util.concurrent.ConcurrentHashMap<String, Long>()

        fun wasRecentlyPosted(articleId: String, title: String, body: String): Boolean {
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
