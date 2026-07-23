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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.prod.contentnews.core.model.AppThemeMode
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.push.PushIntents
import com.prod.contentnews.push.PushTokenRegistrar
import com.prod.contentnews.update.FlexibleInAppUpdate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var deepLinkArticleId by mutableStateOf<String?>(null)
    private var updateDownloaded by mutableStateOf(false)
    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var flexibleUpdate: FlexibleInAppUpdate? = null

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            activityScope.launch {
                runCatching { PushTokenRegistrar.registerIfAvailable(this@MainActivity) }
            }
        }
    }

    private val appUpdateLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) {
        // Flexible download continues in the background whether accepted or not.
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

        flexibleUpdate = FlexibleInAppUpdate(
            activity = this,
            updateLauncher = appUpdateLauncher,
            onUpdateDownloaded = { updateDownloaded = true },
        ).also { it.start() }

        val dependencies = ContentNewsApplication.from(this).appContainer.dependencies

        setContent {
            val preferences by dependencies.preferencesRepository.preferences.collectAsState(
                UserNewsPreferences(),
            )
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (preferences.themeMode) {
                AppThemeMode.System -> systemDark
                AppThemeMode.Light -> false
                AppThemeMode.Dark -> true
            }
            SideEffect {
                val barStyle = if (darkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
            }

            val snackbarHostState = remember { SnackbarHostState() }
            LaunchedEffect(updateDownloaded) {
                if (!updateDownloaded) return@LaunchedEffect
                val result = snackbarHostState.showSnackbar(
                    message = "Update ready to install",
                    actionLabel = "Restart",
                    duration = SnackbarDuration.Indefinite,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    flexibleUpdate?.completeUpdate()
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                App(
                    dependencies = dependencies,
                    deepLinkArticleId = deepLinkArticleId,
                    onDeepLinkConsumed = { deepLinkArticleId = null },
                )
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 72.dp),
                )
            }
        }

        // After UI is ready: Android 13+ system dialog “Allow notifications?”
        window.decorView.post { maybeRequestNotificationPermission() }
    }

    override fun onResume() {
        super.onResume()
        flexibleUpdate?.onResume()
    }

    override fun onDestroy() {
        flexibleUpdate?.stop()
        flexibleUpdate = null
        super.onDestroy()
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
