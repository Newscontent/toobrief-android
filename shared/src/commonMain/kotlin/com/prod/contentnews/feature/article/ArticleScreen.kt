package com.prod.contentnews.feature.article

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.prod.contentnews.AppDependencies
import com.prod.contentnews.util.feedSummaryText
import com.prod.contentnews.util.heroImageModel
import com.prod.contentnews.util.rememberHeroImageRequest
import com.prod.contentnews.util.relativePublishedTime

@Composable
fun ArticleRoute(
    dependencies: AppDependencies,
    articleId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: ArticleViewModel = viewModel(key = articleId) {
        ArticleViewModel(
            articleId = articleId,
            observeArticle = dependencies.observeArticle,
            markArticleRead = dependencies.markArticleRead,
            saveArticle = dependencies.saveArticle,
        )
    }
    val article by viewModel.article.collectAsState(initial = null)
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.padding(16.dp),
        ) {
            Text("Back")
        }
        val currentArticle = article
        if (currentArticle == null) {
            Text(
                text = "Article unavailable offline.",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            return@Column
        }
        val heroImage = currentArticle.heroImageModel(dependencies.apiBaseUrl)
        val heroImageRequest = rememberHeroImageRequest(heroImage)
        if (heroImageRequest != null) {
            AsyncImage(
                model = heroImageRequest,
                contentDescription = currentArticle.headline,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)),
                contentScale = ContentScale.Crop,
            )
        }
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text(
                text = "Source: ${currentArticle.publisher.name}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = currentArticle.headline,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                ),
            )
            Spacer(modifier = Modifier.height(12.dp))
            currentArticle.feedSummaryText()?.let { summaryText ->
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 24.sp,
                    ),
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
            Text(
                text = "${currentArticle.publisher.name} / ${currentArticle.relativePublishedTime()}",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.outline,
                ),
            )
            Spacer(modifier = Modifier.height(20.dp))
            OutlinedButton(
                onClick = { uriHandler.openUri(currentArticle.originalUrl) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Open original source")
            }
            OutlinedButton(
                onClick = { viewModel.setSaved(currentArticle.id, !currentArticle.isSaved) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (currentArticle.isSaved) "Remove saved" else "Save article")
            }
        }
    }
}
