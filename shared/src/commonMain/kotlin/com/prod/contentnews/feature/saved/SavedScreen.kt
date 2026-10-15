package com.prod.contentnews.feature.saved

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.prod.contentnews.AppDependencies
import com.prod.contentnews.ui.theme.Dimens
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.feedCanvasColor
import com.prod.contentnews.ui.theme.feedCardInkColor
import com.prod.contentnews.ui.theme.feedCardMutedColor
import com.prod.contentnews.ui.theme.feedCardSurfaceColor
import com.prod.contentnews.util.heroImageModel
import com.prod.contentnews.util.heroThumbnailUrl
import com.prod.contentnews.util.rememberHeroImageRequest
import com.prod.contentnews.util.relativePublishedTime
import com.prod.contentnews.util.sanitizeNewsText

@Composable
fun SavedRoute(
    dependencies: AppDependencies,
    onOpenArticle: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val viewModel: SavedViewModel = viewModel {
        SavedViewModel(
            observeSavedArticles = dependencies.observeSavedArticles,
            saveArticle = dependencies.saveArticle,
        )
    }
    val articles by viewModel.savedArticles.collectAsState(initial = emptyList())
    val canvas = feedCanvasColor()
    val ink = feedCardInkColor()
    val muted = feedCardMutedColor()
    val accent = feedAccentColor()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(canvas)
            .padding(horizontal = Dimens.ScreenHorizontal),
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.padding(top = 4.dp)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to profile")
            }
        }
        Text(
            text = "YOUR LIBRARY",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = accent,
            modifier = Modifier.padding(top = 22.dp, bottom = 4.dp),
        )
        Text(
            text = "Saved stories",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = ink,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Text(
            text = if (articles.isEmpty()) "Build your learning shelf" else "${articles.size} briefs ready to revisit",
            style = MaterialTheme.typography.bodyMedium,
            color = muted,
            modifier = Modifier.padding(bottom = 18.dp),
        )
        if (articles.isEmpty()) {
            EmptySavedState(modifier = Modifier.fillMaxSize())
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(articles, key = { article -> article.id }) { article ->
                    SavedArticleRow(
                        article = article,
                        apiBaseUrl = dependencies.apiBaseUrl,
                        onOpen = { onOpenArticle(article.id) },
                        onRemove = { viewModel.removeSaved(article.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedArticleRow(
    article: com.prod.contentnews.core.model.Article,
    apiBaseUrl: String,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    val imageModel = article.heroImageModel(apiBaseUrl, widthPx = 480)
    val imageRequest = rememberHeroImageRequest(
        imageModel,
        widthPx = 480,
        placeholderUrl = article.heroThumbnailUrl(apiBaseUrl),
    )

    val surface = feedCardSurfaceColor()
    val ink = feedCardInkColor()
    val muted = feedCardMutedColor()
    val accent = feedAccentColor()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(Dimens.CardRadius),
        colors = CardDefaults.cardColors(containerColor = surface),
        elevation = CardDefaults.cardElevation(defaultElevation = Dimens.CardElevation),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(14.dp)),
            ) {
                if (imageRequest != null) {
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = article.headline,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = article.category.displayName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1,
                )
                Text(
                    text = article.headline.sanitizeNewsText(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = ink,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${article.publisher.name}  ·  ${article.relativePublishedTime()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    Icons.Filled.Bookmark,
                    contentDescription = "Remove bookmark",
                    tint = accent,
                )
            }
        }
    }
}

@Composable
private fun EmptySavedState(modifier: Modifier = Modifier) {
    val accent = feedAccentColor()
    val muted = feedCardMutedColor()
    val ink = feedCardInkColor()
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.CardRadius))
                .background(feedCardSurfaceColor())
                .padding(horizontal = 28.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                Icons.Outlined.BookmarkBorder,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = accent,
            )
            Text(
                text = "Nothing saved yet",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = ink,
            )
            Text(
                text = "Bookmark a brief while reading — build a shelf of Mind Fuel you can reopen anytime.",
                style = MaterialTheme.typography.bodyLarge,
                color = muted,
                textAlign = TextAlign.Center,
            )
        }
    }
}
