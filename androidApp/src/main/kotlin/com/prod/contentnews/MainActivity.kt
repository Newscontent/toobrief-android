package com.prod.contentnews

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.prod.contentnews.push.PushIntents
import com.prod.contentnews.push.PushTokenRegistrar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var deepLinkArticleId by mutableStateOf<String?>(null)
    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            activityScope.launch {
                runCatching { PushTokenRegistrar.registerIfAvailable(this@MainActivity) }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        deepLinkArticleId = intent.articleIdExtra()
        recordPushOpenIfPresent(intent)

        val dependencies = ContentNewsApplication.from(this).appContainer.dependencies

        setContent {
            App(
                dependencies = dependencies,
                deepLinkArticleId = deepLinkArticleId,
                onDeepLinkConsumed = { deepLinkArticleId = null },
            )
        }

        // After UI is ready: Android 13+ system dialog “Allow notifications?”
        window.decorView.post { maybeRequestNotificationPermission() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkArticleId = intent.articleIdExtra()
        recordPushOpenIfPresent(intent)
    }

    private fun recordPushOpenIfPresent(intent: Intent) {
        val articleId = intent.articleIdExtra().orEmpty()
        val notificationId = intent.getStringExtra(PushIntents.EXTRA_NOTIFICATION_ID)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        if (articleId.isEmpty() && notificationId.isNullOrEmpty()) return
        val analytics = ContentNewsApplication.from(this).appContainer.dependencies.newsAnalytics
        activityScope.launch {
            runCatching {
                analytics.recordPushOpen(
                    articleId = articleId,
                    notificationId = notificationId,
                )
            }
        }
    }

    private fun maybeRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun Intent.articleIdExtra(): String? =
        getStringExtra(PushIntents.EXTRA_ARTICLE_ID)?.trim()?.takeIf { it.isNotEmpty() }
}
