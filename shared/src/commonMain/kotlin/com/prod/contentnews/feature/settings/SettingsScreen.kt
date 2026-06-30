package com.prod.contentnews.feature.settings

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.prod.contentnews.AppDependencies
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
            Text(
                text = "Controls",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Daily digest", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "One useful briefing instead of noisy alerts.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(
                    checked = preferences.dailyDigestEnabled,
                    onCheckedChange = viewModel::setDailyDigestEnabled,
                )
            }
        }
        item {
            Text("Hide categories", style = MaterialTheme.typography.titleLarge)
        }
        items(viewModel.categories, key = { category -> category.name }) { category ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(category.displayName, modifier = Modifier.weight(1f))
                Switch(
                    checked = category in preferences.hiddenCategories,
                    onCheckedChange = { hidden ->
                        viewModel.setCategoryHidden(category, hidden)
                    },
                )
            }
        }
        item {
            Text("Blocked publishers", style = MaterialTheme.typography.titleLarge)
            Text("Use publisher IDs such as github-blog, openai, or android-developers.")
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
            Text("Blocked keywords", style = MaterialTheme.typography.titleLarge)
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
            Text("Legal & privacy", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "We cache licensed summaries and your preferences on-device. Full articles always open at the original publisher.",
                style = MaterialTheme.typography.bodySmall,
            )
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
