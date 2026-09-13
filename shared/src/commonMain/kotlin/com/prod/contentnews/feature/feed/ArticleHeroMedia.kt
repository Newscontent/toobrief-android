package com.prod.contentnews.feature.feed

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory

@Composable
expect fun ArticleHeroMedia(
    article: Article,
    imageModel: String?,
    apiBaseUrl: String,
    isActive: Boolean,
    videoAutoplayEnabled: Boolean = true,
    soundEnabled: Boolean = false,
    modifier: Modifier = Modifier,
    onHeroUnavailable: (() -> Unit)? = null,
)

@Composable
fun categoryPlaceholderColor(category: NewsCategory): androidx.compose.ui.graphics.Color {
    return androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant
}
