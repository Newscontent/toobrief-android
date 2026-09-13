package com.prod.contentnews.feature.focus

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prod.contentnews.AppDependencies
import com.prod.contentnews.core.model.FocusPack
import com.prod.contentnews.ui.theme.Dimens
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.feedCanvasColor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusPacksScreen(
    dependencies: AppDependencies,
    onBack: () -> Unit,
    onOpenArticle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = feedAccentColor()
    val canvas = feedCanvasColor()
    val scope = rememberCoroutineScope()
    val articles by dependencies.observeTrustedFeed().collectAsState(initial = emptyList())
    var status by remember { mutableStateOf<String?>(null) }
    var packArticles by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = canvas,
        topBar = {
            TopAppBar(
                title = { Text("Focus Packs") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Dimens.ScreenHorizontal),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    text = "Offline revision sets for exams and careers. Free packs download from your feed cache.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(FocusPack.catalog, key = { it.id }) { pack ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    Text(
                        text = pack.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = pack.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                val pool = articles.ifEmpty {
                                    runCatching { dependencies.observeTrustedFeed().first() }.getOrDefault(emptyList())
                                }
                                val matched = pool
                                    .filter { it.category.name in pack.categoryNames }
                                    .take(pack.targetCount)
                                packArticles = matched.map { it.id to it.headline }
                                status = if (matched.isEmpty()) {
                                    "No matching briefs cached yet — open Exam/Jobs hubs, then retry."
                                } else {
                                    "Packed ${matched.size} briefs for offline revision."
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(if (pack.isPremium) "Unlock" else "Build pack")
                    }
                }
            }
            status?.let { message ->
                item {
                    Text(text = message, color = accent, style = MaterialTheme.typography.bodyMedium)
                }
            }
            items(packArticles, key = { it.first }) { (id, headline) ->
                Text(
                    text = headline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenArticle(id) }
                        .padding(vertical = 8.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                )
            }
        }
    }
}
