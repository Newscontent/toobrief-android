package com.prod.contentnews.feature.feed

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.prod.contentnews.core.model.Article

@Composable
actual fun ArticleHeroMedia(
    article: Article,
    imageModel: String?,
    apiBaseUrl: String,
    isActive: Boolean,
    videoAutoplayEnabled: Boolean,
    modifier: Modifier,
    onHeroUnavailable: (() -> Unit)?,
) {
    // iOS stub — image/video playback not implemented.
}
