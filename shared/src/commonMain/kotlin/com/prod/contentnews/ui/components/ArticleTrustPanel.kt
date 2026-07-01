package com.prod.contentnews.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.TrustSignal

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArticleTrustPanel(
    article: Article,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Source: ${article.publisher.name}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val licenseLabel = article.trustSignals.firstOrNull { signal ->
            signal.label == "Rights"
        }?.detail?.toLicenseLabel() ?: "Licensed summary"
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Text(
                text = licenseLabel,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        if (licenseLabel.contains("metadata", ignoreCase = true) ||
            licenseLabel.contains("link only", ignoreCase = true)
        ) {
            Text(
                text = "Headline and link only — tap below to read the full story at the publisher.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (article.trustSignals.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                article.trustSignals.forEach { signal ->
                    TrustChip(signal = signal)
                }
            }
        }
    }
}

@Composable
private fun TrustChip(signal: TrustSignal) {
    AssistChip(
        onClick = {},
        enabled = false,
        label = { Text("${signal.label}: ${signal.detail}") },
    )
}

private fun String.toLicenseLabel(): String =
    when (this) {
        "MetadataOnly" -> "Link only (metadata)"
        "LicensedSummary" -> "Licensed summary"
        "PublicDomain" -> "Public domain"
        "PublisherApi" -> "Publisher API"
        else -> this
    }
