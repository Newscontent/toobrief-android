package com.prod.contentnews.feature.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.prod.contentnews.AppDependencies
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.LaunchCatalog
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.util.relativePublishedTime

@Composable
fun SearchRoute(
    dependencies: AppDependencies,
    onOpenArticle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: SearchViewModel = viewModel {
        SearchViewModel(
            searchArticles = dependencies.searchArticles,
            saveArticle = dependencies.saveArticle,
        )
    }
    val query by viewModel.currentQuery.collectAsState()
    val results by viewModel.results.collectAsState()
    val preferences by dependencies.preferencesRepository.preferences.collectAsState(UserNewsPreferences())

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            DiscoverHeader(language = preferences.language.displayName)
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::setQuery,
                label = { Text("Search news, topics, schemes, prices") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            QuickActionGrid(
                actions = listOf(
                    "Top Stories",
                    "Trending",
                    "AI",
                    "Tech Companies",
                    "Layoffs",
                    "Sports",
                    "Bollywood",
                    "Hollywood",
                    "Agriculture",
                    "Mandi Prices",
                    "Government Schemes",
                    "Local Jobs",
                    "Weather",
                    "Health",
                    "Education",
                ),
                onAction = viewModel::setQuery,
            )
        }
        item {
            SectionTitle("Local utility")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                UtilityCard(
                    title = "Farmers",
                    body = "Crop alerts, mandi prices, weather, subsidy updates.",
                    modifier = Modifier.weight(1f),
                )
                UtilityCard(
                    title = "Villages",
                    body = "District news, jobs, health, education, finance.",
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            SectionTitle("Your notifications")
            NotificationCard("Daily briefing can alert you once instead of sending noisy updates.")
        }
        item {
            SectionTitle("Topics")
            TopicChips(
                topics = LaunchCatalog.localPriorityCategories.map { it.displayName },
                onTopic = viewModel::setQuery,
            )
        }
        item {
            SectionTitle(if (query.isBlank()) "Latest from your cache" else "Search results")
        }
        items(results.take(20), key = { article -> article.id }) { article ->
            DiscoverArticleCard(
                article = article,
                onOpen = { onOpenArticle(article.originalUrl) },
                onSavedChange = { viewModel.setSaved(article.id, !article.isSaved) },
            )
        }
        if (results.isEmpty()) {
            item {
                EmptyDiscoverState(query = query)
            }
        }
    }
}

@Composable
private fun DiscoverHeader(language: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Discover", style = MaterialTheme.typography.headlineMedium)
        Text(
            text = "Find trusted stories, local updates, and practical information in $language.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun QuickActionGrid(
    actions: List<String>,
    onAction: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.chunked(3).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { action ->
                    AssistChip(
                        onClick = { onAction(action) },
                        label = { Text(action) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Column {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun UtilityCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(
        modifier = modifier,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun NotificationCard(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun TopicChips(
    topics: List<String>,
    onTopic: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        topics.chunked(3).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { topic ->
                    AssistChip(
                        onClick = { onTopic(topic) },
                        label = { Text(topic) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoverArticleCard(
    article: Article,
    onOpen: () -> Unit,
    onSavedChange: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = article.headline,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = article.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
            )
            Text(
                text = "${article.publisher.name} / ${article.category.displayName} / ${article.relativePublishedTime()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
            FilledTonalButton(onClick = onSavedChange) {
                Text(if (article.isSaved) "Saved" else "Save")
            }
        }
    }
}

@Composable
private fun EmptyDiscoverState(query: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = if (query.isBlank()) {
                "Pull to refresh the feed first, then Discover will show recent stories here."
            } else {
                "No cached stories match \"$query\" yet."
            },
            modifier = Modifier.padding(18.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
