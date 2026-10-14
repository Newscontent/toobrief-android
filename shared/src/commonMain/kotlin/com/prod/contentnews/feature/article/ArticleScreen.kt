package com.prod.contentnews.feature.article

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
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
import com.prod.contentnews.core.localization.LocalizedStrings
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.ui.components.ArticleTrustPanel
import com.prod.contentnews.ui.theme.Dimens
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.feedCanvasColor
import com.prod.contentnews.util.SafeExternalUrl
import com.prod.contentnews.util.absolutePublishedDate
import com.prod.contentnews.util.feedSummaryText
import com.prod.contentnews.util.heroImageModel
import com.prod.contentnews.util.heroThumbnailUrl
import com.prod.contentnews.util.rememberHeroImageRequest
import com.prod.contentnews.util.rememberHeroImageWidthPx
import com.prod.contentnews.util.relativePublishedTime
import com.prod.contentnews.util.sanitizeNewsText
import kotlinx.coroutines.launch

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
            ensureArticle = dependencies.ensureArticle,
            markArticleRead = dependencies.markArticleRead,
            saveArticle = dependencies.saveArticle,
            preferencesRepository = dependencies.preferencesRepository,
            articleSpeechReader = dependencies.articleSpeechReader,
            newsAnalytics = dependencies.newsAnalytics,
        )
    }
    val article by viewModel.article.collectAsState(initial = null)
    val isLoading by viewModel.isLoading.collectAsState()
    val isSpeaking by viewModel.isSpeaking.collectAsState()
    val preferences by dependencies.preferencesRepository.preferences.collectAsState(UserNewsPreferences())
    val strings = remember(preferences.language) { LocalizedStrings.forLanguage(preferences.language) }
    val uriHandler = LocalUriHandler.current
    val colors = MaterialTheme.colorScheme
    val shareScope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(feedCanvasColor())
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(
                onClick = {
                    viewModel.stopSpeaking()
                    onBack()
                },
                colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurface),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = strings.back,
                    )
                    Text(
                        text = strings.back,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
            val current = article
            if (current != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { viewModel.toggleSpeak(current) }) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Filled.VolumeUp else Icons.Outlined.VolumeUp,
                            contentDescription = if (isSpeaking) strings.stopListening else strings.listen,
                            tint = if (isSpeaking) feedAccentColor() else colors.onSurface,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            viewModel.recordShare(current.id)
                            shareScope.launch {
                                com.prod.contentnews.platform.shareArticleToWhatsApp(
                                    article = current,
                                    apiBaseUrl = dependencies.apiBaseUrl,
                                    referrerUserId = null,
                                )
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = strings.share,
                            tint = colors.onSurface,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }

        val currentArticle = article
        if (currentArticle == null) {
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = feedAccentColor())
                }
            } else {
                Text(
                    text = strings.articleUnavailable,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                androidx.compose.material3.Button(
                    onClick = viewModel::retryLoad,
                    modifier = Modifier.padding(horizontal = 20.dp),
                ) { Text("Retry") }
            }
            return@Column
        }

        val heroWidthPx = rememberHeroImageWidthPx()
        val heroImage = currentArticle.heroImageModel(dependencies.apiBaseUrl, widthPx = heroWidthPx)
        val heroImageRequest = rememberHeroImageRequest(
            imageUrl = heroImage,
            widthPx = heroWidthPx,
            placeholderUrl = currentArticle.heroThumbnailUrl(dependencies.apiBaseUrl),
        )
        if (heroImageRequest != null) {
            AsyncImage(
                model = heroImageRequest,
                contentDescription = currentArticle.headline,
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(228.dp)
                    .clip(RoundedCornerShape(Dimens.CardRadius)),
                contentScale = ContentScale.Crop,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        Column(modifier = Modifier.widthIn(max = 680.dp).padding(horizontal = 22.dp, vertical = 18.dp)) {
            Text(
                text = currentArticle.category.displayName.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = feedAccentColor(),
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(feedAccentColor().copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = currentArticle.headline.sanitizeNewsText(),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface,
            )
            Spacer(modifier = Modifier.height(16.dp))
            currentArticle.feedSummaryText()?.let { summaryText ->
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurface,
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
            Text(
                text = "${currentArticle.publisher.name} · ${currentArticle.relativePublishedTime()} · ${currentArticle.absolutePublishedDate()}",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = colors.onSurfaceVariant,
                ),
            )
            Spacer(modifier = Modifier.height(24.dp))
            ArticleTrustPanel(
                article = currentArticle,
                sourcePrefix = strings.sourcePrefix,
                headlineLinkOnly = strings.headlineLinkOnly,
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = {
                    val url = currentArticle.originalUrl.trim()
                    SafeExternalUrl.sanitizeBrowsable(url)?.let { safeUrl ->
                        uriHandler.openUri(safeUrl)
                    }
                },
                enabled = currentArticle.originalUrl.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = feedAccentColor(),
                    contentColor = colors.onPrimary,
                ),
                shape = RoundedCornerShape(Dimens.FieldRadius),
            ) {
                Text(
                    text = strings.openOriginalSource,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    viewModel.setSaved(currentArticle.id, !currentArticle.isSaved)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (currentArticle.isSaved) feedAccentColor() else colors.onSurface,
                ),
                border = BorderStroke(1.dp, if (currentArticle.isSaved) feedAccentColor() else colors.outline),
                shape = RoundedCornerShape(Dimens.FieldRadius),
            ) {
                Text(
                    text = if (currentArticle.isSaved) strings.removeSaved else strings.saveArticle,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
