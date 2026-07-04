package com.prod.contentnews.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.prod.contentnews.AppDependencies
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.AppThemeMode
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.TextSizePreference
import com.prod.contentnews.core.model.UserNewsPreferences

@Composable
fun SettingsRoute(
    dependencies: AppDependencies,
    modifier: Modifier = Modifier,
) {
    val viewModel: SettingsViewModel = viewModel {
        SettingsViewModel(preferencesRepository = dependencies.preferencesRepository)
    }
    val preferences by viewModel.preferences.collectAsState(initial = UserNewsPreferences())
    var publisherId by remember { mutableStateOf("") }
    var keyword by remember { mutableStateOf("") }
    val uriHandler = LocalUriHandler.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            ProfileHero(
                language = preferences.language.displayName,
                theme = preferences.themeMode.name,
                textSize = preferences.textSize.name,
                modifier = Modifier.padding(top = 22.dp),
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                PreferenceSummaryCard(
                    icon = Icons.Filled.Language,
                    title = "Language",
                    value = preferences.language.displayName,
                    modifier = Modifier.weight(1f),
                )
                PreferenceSummaryCard(
                    icon = Icons.Filled.Palette,
                    title = "Reading style",
                    value = "${preferences.themeMode.name} / ${preferences.textSize.name}",
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            SettingsPanel(
                icon = Icons.Filled.Language,
                title = "Choose language",
                subtitle = "Personalize headlines and local utility coverage.",
            ) {
                OptionPills(
                    values = AppLanguage.entries.toList(),
                    selected = preferences.language,
                    label = { language ->
                        val tag = "${language.displayName} (${language.languageTag})"
                        // Non-English feeds are not yet available — mark them clearly
                        if (language == AppLanguage.English) tag else "$tag  · Soon"
                    },
                    enabled = { language -> language == AppLanguage.English },
                    onSelected = { language ->
                        if (language == AppLanguage.English) viewModel.setLanguage(language)
                    },
                )
            }
        }
        item {
            SettingsPanel(
                icon = Icons.Filled.Tune,
                title = "Appearance",
                subtitle = "Tune the app for bright rooms, night reading, or tablet comfort.",
            ) {
                OptionPills(
                    values = AppThemeMode.entries.toList(),
                    selected = preferences.themeMode,
                    label = { it.name },
                    onSelected = viewModel::setThemeMode,
                )
                Spacer(modifier = Modifier.height(10.dp))
                OptionPills(
                    values = TextSizePreference.entries.toList(),
                    selected = preferences.textSize,
                    label = { it.name },
                    onSelected = viewModel::setTextSize,
                )
            }
        }
        item {
            SectionTitle("Topics you control")
        }
        items(viewModel.localPriorityCategories, key = { category -> category.name }) { category ->
            TopicPreferenceRow(
                category = category,
                preferences = preferences,
                onInterested = { interested ->
                    viewModel.setFavoriteTopic(category.displayName, interested)
                    if (interested) viewModel.setCategoryHidden(category, false)
                },
                onHidden = { hidden ->
                    viewModel.setCategoryHidden(category, hidden)
                    if (hidden) viewModel.setFavoriteTopic(category.displayName, false)
                },
            )
        }
        item {
            PublisherBlockPanel(
                blockedPublisherIds = preferences.blockedPublisherIds,
                onUnblock = viewModel::unblockPublisher,
                onBlockById = { id -> viewModel.blockPublisher(id) },
            )
        }
        item {
            SettingsPanel(
                icon = Icons.Filled.Security,
                title = "Keyword filter",
                subtitle = "Hide all articles containing these words anywhere in the headline or summary.",
            ) {
                BlockInput(
                    value = keyword,
                    onValueChange = { keyword = it },
                    label = "Keyword",
                    onAdd = {
                        viewModel.blockKeyword(keyword)
                        keyword = ""
                    },
                )
                ChipList(values = preferences.blockedKeywords, onRemove = viewModel::unblockKeyword)
            }
        }
        item {
            SupportPanel(
                onFeedback = { uriHandler.openUri("mailto:support@cubicalrants.cloud?subject=Trusted%20News%20feedback") },
                onShare = { uriHandler.openUri("https://cubicalrants.cloud") },
                onPrivacy = { uriHandler.openUri(LegalUrls.PRIVACY_POLICY) },
                onTerms = { uriHandler.openUri(LegalUrls.TERMS_OF_SERVICE) },
                onTakedown = { uriHandler.openUri(LegalUrls.CONTENT_TAKEDOWN) },
            )
        }
        item {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun ProfileHero(
    language: String,
    theme: String,
    textSize: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF4C1D95), Color(0xFF1E3A8A), Color(0xFF0F766E)),
                    ),
                )
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Profile",
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "Your reading setup, saved preferences, and source controls in one clean place.",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.86f),
            )
            Text(
                text = "$language / $theme / $textSize text",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.72f),
            )
        }
    }
}

@Composable
private fun PreferenceSummaryCard(
    icon: ImageVector,
    title: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsPanel(
    icon: ImageVector,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> OptionPills(
    values: List<T>,
    selected: T,
    label: (T) -> String,
    onSelected: (T) -> Unit,
    enabled: (T) -> Boolean = { true },
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        values.forEach { value ->
            val isSelected = value == selected
            val isEnabled = enabled(value)
            Surface(
                modifier = Modifier.clickable(enabled = isEnabled) { onSelected(value) },
                shape = RoundedCornerShape(999.dp),
                color = when {
                    isSelected -> MaterialTheme.colorScheme.primary
                    isEnabled -> MaterialTheme.colorScheme.surfaceVariant
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                },
            ) {
                Text(
                    text = label(value),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = when {
                        isSelected -> MaterialTheme.colorScheme.onPrimary
                        isEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    },
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.ExtraBold,
    )
}

@Composable
private fun TopicPreferenceRow(
    category: NewsCategory,
    preferences: UserNewsPreferences,
    onInterested: (Boolean) -> Unit,
    onHidden: (Boolean) -> Unit,
) {
    val interested = category.displayName in preferences.favoriteTopics
    val hidden = category in preferences.hiddenCategories
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                hidden -> MaterialTheme.colorScheme.errorContainer
                interested -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surface
            },
        ),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(category.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = when {
                        interested -> "Boosted in your feed"
                        hidden -> "Hidden from your feed"
                        else -> "Neutral priority"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalButton(onClick = { onInterested(!interested) }) {
                Text(if (interested) "Liked" else "Like")
            }
            Button(onClick = { onHidden(!hidden) }) {
                Text(if (hidden) "Show" else "Hide")
            }
        }
    }
}

@Composable
private fun BlockInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    onAdd: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        Button(onClick = onAdd, enabled = value.isNotBlank()) {
            Text("Add")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipList(
    values: Set<String>,
    onRemove: (String) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        values.sorted().forEach { value ->
            Surface(
                modifier = Modifier.clickable { onRemove(value) },
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Text(
                    text = "$value  x",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PublisherBlockPanel(
    blockedPublisherIds: Set<String>,
    onUnblock: (String) -> Unit,
    onBlockById: (String) -> Unit,
) {
    var publisherSearch by remember { mutableStateOf("") }

    SettingsPanel(
        icon = Icons.Filled.Security,
        title = "Block publishers",
        subtitle = "Search by publisher name and tap to block. Hidden from your feed immediately.",
    ) {
        OutlinedTextField(
            value = publisherSearch,
            onValueChange = { publisherSearch = it },
            label = { Text("Search publisher name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (publisherSearch.isNotBlank()) {
            val normalised = publisherSearch.trim().lowercase().replace(" ", "-")
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    onBlockById(normalised)
                    publisherSearch = ""
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Block \"$publisherSearch\"")
            }
        }
        if (blockedPublisherIds.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Blocked publishers",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ChipList(values = blockedPublisherIds, onRemove = onUnblock)
        }
    }
}

@Composable
private fun SupportPanel(
    onFeedback: () -> Unit,
    onShare: () -> Unit,
    onPrivacy: () -> Unit,
    onTerms: () -> Unit,
    onTakedown: () -> Unit,
) {
    SettingsPanel(
        icon = Icons.Filled.Security,
        title = "Support and legal",
        subtitle = "Feedback, sharing, privacy, and content reports.",
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(onClick = onFeedback, modifier = Modifier.weight(1f)) {
                Text("Feedback")
            }
            Button(onClick = onShare, modifier = Modifier.weight(1f)) {
                Text("Share app")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onPrivacy, modifier = Modifier.weight(1f)) {
                Text("Privacy")
            }
            Button(onClick = onTerms, modifier = Modifier.weight(1f)) {
                Text("Terms")
            }
            Button(onClick = onTakedown, modifier = Modifier.weight(1f)) {
                Text("Report")
            }
        }
    }
}

object LegalUrls {
    const val PRIVACY_POLICY = "https://cubicalrants.cloud/privacy"
    const val TERMS_OF_SERVICE = "https://cubicalrants.cloud/terms"
    const val CONTENT_TAKEDOWN = "mailto:legal@cubicalrants.cloud?subject=Trusted%20News%20takedown"
}
