package com.prod.contentnews

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import com.prod.contentnews.push.PushIntents

class MainActivity : ComponentActivity() {
    private var deepLinkArticleId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        deepLinkArticleId = intent.articleIdExtra()

        val dependencies = ContentNewsApplication.from(this).appContainer.dependencies

        setContent {
            App(
                dependencies = dependencies,
                deepLinkArticleId = deepLinkArticleId,
                onDeepLinkConsumed = { deepLinkArticleId = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkArticleId = intent.articleIdExtra()
    }

    private fun Intent.articleIdExtra(): String? =
        getStringExtra(PushIntents.EXTRA_ARTICLE_ID)?.trim()?.takeIf { it.isNotEmpty() }
}
