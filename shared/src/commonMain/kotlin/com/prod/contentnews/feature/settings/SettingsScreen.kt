package com.prod.contentnews.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            ProfileHeader(
                language = preferences.language.displayName,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
        item {
            AccountCard()
        }
        item {
            SettingsSection("Language")
            OptionChips(
                values = AppLanguage.entries.toList(),
                selected = preferences.language,
                label = { language -> "${language.displayName} (${language.languageTag})" },
                onSelected = viewModel::setLanguage,
            )
        }
        item {
            SettingsSection("Appearance")
            OptionChips(
                values = AppThemeMode.entries.toList(),
                selected = preferences.themeMode,
                label = { it.name },
                onSelected = viewModel::setThemeMode,
            )
            OptionChips(
                values = TextSizePreference.entries.toList(),
                selected = preferences.textSize,
                label = { it.name },
                onSelected = viewModel::setTextSize,
            )
        }
        item {
            SettingsSection("Your preferences")
            Text(
                text = "Mark topics as interested to boost them. Hide topics to reduce them completely.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
            SettingsSection("Advanced source controls")
            Text(
                text = "For power users: block exact publisher IDs or keywords.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BlockInput(
                value = publisherId,
                onValueChange = { publisherId = it },
                label = "Publisher ID",
                onAdd = {
                    viewModel.blockPublisher(publisherId)
                    publisherId = ""
                },
            )
            ChipList(
                values = preferences.blockedPublisherIds,
                onRemove = viewModel::unblockPublisher,
            )
        }
        item {
            BlockInput(
                value = keyword,
                onValueChange = { keyword = it },
                label = "Keyword",
                onAdd = {
                    viewModel.blockKeyword(keyword)
                    keyword = ""
                },
            )
            ChipList(
                values = preferences.blockedKeywords,
                onRemove = viewModel::unblockKeyword,
            )
        }
        item {
            SettingsSection("Support and legal")
            FilledTonalButton(
                onClick = { uriHandler.openUri("mailto:support@cubicalrants.cloud?subject=Trusted%20News%20feedback") },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Send feedback")
            }
            Button(
                onClick = { uriHandler.openUri("https://cubicalrants.cloud") },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Share this app")
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { uriHandler.openUri(LegalUrls.PRIVACY_POLICY) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Privacy policy")
            }
            Button(
                onClick = { uriHandler.openUri(LegalUrls.TERMS_OF_SERVICE) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Terms of service")
            }
            Button(
                onClick = { uriHandler.openUri(LegalUrls.CONTENT_TAKEDOWN) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Report content / takedown")
            }
        }
    }
}

@Composable
private fun ProfileHeader(
    language: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Profile", style = MaterialTheme.typography.headlineMedium)
        Text(
            text = "Personalize trusted news for your language, region, and reading style.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "Current language: $language",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun AccountCard() {
    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "No account required",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = "Bookmarks and preferences work on this device today. Account sync is reserved for the backend sync phase.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun SettingsSection(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun <T> OptionChips(
    values: List<T>,
    selected: T,
    label: (T) -> String,
    onSelected: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        values.chunked(3).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { value ->
                    AssistChip(
                        onClick = { onSelected(value) },
                        label = {
                            Text(
                                text = if (value == selected) "${label(value)} selected" else label(value),
                            )
                        },
                    )
                }
            }
        }
    }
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
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(category.displayName, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = when {
                        interested -> "Interested"
                        hidden -> "Not interested"
                        else -> "Neutral"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AssistChip(
                onClick = { onInterested(!interested) },
                label = { Text(if (interested) "Liked" else "Like") },
            )
            AssistChip(
                onClick = { onHidden(!hidden) },
                label = { Text(if (hidden) "Hidden" else "Hide") },
            )
        }
    }
}

object LegalUrls {
    const val PRIVACY_POLICY = "https://cubicalrants.cloud/privacy"
    const val TERMS_OF_SERVICE = "https://cubicalrants.cloud/terms"
    const val CONTENT_TAKEDOWN = "mailto:legal@cubicalrants.cloud?subject=Trusted%20News%20takedown"
}

@Composable
private fun BlockInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    onAdd: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = onAdd,
            enabled = value.isNotBlank(),
        ) {
            Text("Block")
        }
    }
}

@Composable
private fun ChipList(
    values: Set<String>,
    onRemove: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        values.sorted().forEach { value ->
            AssistChip(
                onClick = { onRemove(value) },
                label = { Text("$value • tap to remove") },
            )
        }
    }
}
