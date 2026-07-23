package com.prod.contentnews.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.prod.contentnews.core.model.NewsCategory

/**
 * Intentionally blank. Category emoji / "World News" art is banned — feed is
 * image posts only. Kept as a no-op so any leftover call sites cannot regress.
 */
@Composable
fun CategoryHeroPlaceholder(
    category: NewsCategory,
    publisherName: String? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}
