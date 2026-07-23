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
    modifier: Modifier = Modifier,
    onHeroUnavailable: (() -> Unit)? = null,
)

@Composable
fun categoryPlaceholderColor(category: NewsCategory): androidx.compose.ui.graphics.Color {
    val colors = listOf(
        androidx.compose.ui.graphics.Color(0xFF1E3A5F),
        androidx.compose.ui.graphics.Color(0xFF2D4A3E),
        androidx.compose.ui.graphics.Color(0xFF4A2D3E),
        androidx.compose.ui.graphics.Color(0xFF3D3A1E),
        androidx.compose.ui.graphics.Color(0xFF2D3A4A),
    )
    return colors[category.ordinal % colors.size]
}
