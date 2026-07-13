package com.prod.contentnews.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prod.contentnews.core.model.NewsCategory

@Composable
fun CategoryHeroPlaceholder(
    category: NewsCategory,
    publisherName: String? = null,
    modifier: Modifier = Modifier,
) {
    val base = categoryPlaceholderColor(category)
    val gradient = Brush.verticalGradient(
        colors = listOf(
            base,
            base.copy(alpha = 0.72f),
            base.copy(alpha = 0.92f),
        ),
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(gradient),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(28.dp),
        ) {
            Text(
                text = categoryEmoji(category),
                fontSize = 48.sp,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = category.displayName,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                ),
                textAlign = TextAlign.Center,
            )
            if (!publisherName.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = publisherName,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = Color.White.copy(alpha = 0.88f),
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
    }
}

private fun categoryEmoji(category: NewsCategory): String = when (category) {
    NewsCategory.Sports -> "🏏"
    NewsCategory.Bollywood, NewsCategory.Entertainment -> "🎬"
    NewsCategory.Technology, NewsCategory.ArtificialIntelligence, NewsCategory.MachineLearning -> "💻"
    NewsCategory.Business, NewsCategory.Finance, NewsCategory.Startups -> "📈"
    NewsCategory.Science, NewsCategory.Space -> "🔬"
    NewsCategory.Agriculture, NewsCategory.MandiPrices -> "🌾"
    NewsCategory.GovernmentSchemes, NewsCategory.GovernmentPolicies -> "🏛️"
    NewsCategory.WorldNews -> "🌍"
    NewsCategory.Healthcare -> "🏥"
    NewsCategory.Education -> "📚"
    NewsCategory.Weather -> "🌤️"
    NewsCategory.Jobs, NewsCategory.Hiring, NewsCategory.LocalJobs, NewsCategory.Layoffs -> "💼"
    else -> "📰"
}
