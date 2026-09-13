package com.prod.contentnews.feature.feed

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.InterestCard
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.feature.settings.SignalTopicRow
import com.prod.contentnews.feature.settings.isBoosted
import com.prod.contentnews.feature.settings.isMuted

data class TuneTopicOption(
    val label: String,
    val categories: Set<NewsCategory>,
)

fun tuneTopicOptionsFor(article: Article): List<TuneTopicOption> {
    val matches = InterestCard.entries
        .filter { card ->
            card != InterestCard.Trending && article.category in card.categories
        }
        .distinctBy { it.label }
        .map { TuneTopicOption(label = it.label, categories = it.categories) }
    if (matches.isNotEmpty()) return matches.take(4)
    return listOf(
        TuneTopicOption(
            label = article.category.displayName,
            categories = setOf(article.category),
        ),
    )
}

fun TuneTopicOption.isBoosted(selectedLabels: Set<String>): Boolean {
    val card = InterestCard.fromLabel(label)
    return if (card != null) {
        card.isBoosted(selectedLabels)
    } else {
        label in selectedLabels || categories.any { it.displayName in selectedLabels }
    }
}

fun TuneTopicOption.isMuted(hiddenCategories: Set<NewsCategory>): Boolean {
    val card = InterestCard.fromLabel(label)
    return if (card != null) {
        card.isMuted(hiddenCategories)
    } else {
        categories.isNotEmpty() && categories.all { it in hiddenCategories }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TuneBriefTopicsSheet(
    article: Article,
    selectedLabels: Set<String>,
    hiddenCategories: Set<NewsCategory>,
    accent: Color,
    onBoost: (TuneTopicOption, Boolean) -> Unit,
    onMute: (TuneTopicOption, Boolean) -> Unit,
    onShareFeedback: () -> Unit,
    onDismiss: () -> Unit,
    title: String = "Tune this brief’s topics",
    body: String = "Boost what you want more of · Mute what you don’t. Changes shape Mix.",
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val options = remember(article.id, article.category) { tuneTopicOptionsFor(article) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                ),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = article.category.displayName,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
            Spacer(modifier = Modifier.height(12.dp))
            options.forEach { option ->
                val boosted = option.isBoosted(selectedLabels)
                val muted = option.isMuted(hiddenCategories)
                SignalTopicRow(
                    label = option.label,
                    boosted = boosted,
                    muted = muted,
                    accent = accent,
                    onBoost = { onBoost(option, !boosted || muted) },
                    onMute = { onMute(option, !muted) },
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onShareFeedback) {
                Text(
                    text = "Share feedback on brief",
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    }
}
