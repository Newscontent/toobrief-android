package com.prod.contentnews.push

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import com.prod.contentnews.AndroidDependencyGraph
import com.prod.contentnews.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Handles tray action taps (Bookmark) without opening the activity.
 */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != PushIntents.ACTION_BOOKMARK_ARTICLE) return
        val articleId = intent.getStringExtra(PushIntents.EXTRA_ARTICLE_ID).orEmpty().trim()
        if (articleId.isBlank()) {
            Log.w(TAG, "Bookmark action missing articleId")
            return
        }
        val trayId = intent.getIntExtra(PushIntents.EXTRA_TRAY_ID, 0)
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        scope.launch {
            try {
                val deps = AndroidDependencyGraph.getDependencies(
                    context = appContext,
                    apiBaseUrl = BuildConfig.NEWS_API_BASE_URL,
                    useFakeRemote = BuildConfig.USE_FAKE_NEWS,
                    apiKey = BuildConfig.NEWS_API_KEY,
                )
                // Ensure row exists locally (push may arrive before feed cache has the story).
                deps.ensureArticle(articleId)
                try {
                    deps.saveArticle(articleId, saved = true)
                } finally {
                    deps.ensureArticle.releaseProtection(articleId)
                }
                if (trayId != 0) {
                    NotificationManagerCompat.from(appContext).cancel(trayId)
                }
                showToast(appContext, "Saved")
            } catch (error: Exception) {
                Log.w(TAG, "Failed to bookmark articleId=$articleId", error)
                showToast(appContext, "Couldn’t save")
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val TAG = "NotificationAction"
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val mainHandler = Handler(Looper.getMainLooper())

        fun showToast(context: Context, message: String) {
            mainHandler.post {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
