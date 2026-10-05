package com.prod.contentnews.feature.feed

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
expect fun ArticleHeroVideo(
    videoUrl: String,
    thumbnailUrl: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    soundEnabled: Boolean = false,
)
