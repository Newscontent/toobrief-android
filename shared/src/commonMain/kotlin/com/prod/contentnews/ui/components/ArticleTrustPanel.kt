package com.prod.contentnews.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.TrustSignal
import com.prod.contentnews.util.publisherCopyrightLine

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArticleTrustPanel(
    article: Article,
    modifier: Modifier = Modifier,
    sourcePrefix: String = "Source: ",
    headlineLinkOnly: String = "Headline and link only — tap below to read the full story at the publisher.",
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "$sourcePrefix${article.publisher.name}",
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
        )
        Text(
            text = article.publisherCopyrightLine(),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
        val licenseLabel = article.licenseLabel()
        if (licenseLabel.contains("metadata", ignoreCase = true) ||
            licenseLabel.contains("link only", ignoreCase = true)
        ) {
            Text(
                text = headlineLinkOnly,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
        if (article.trustSignals.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                article.trustSignals.forEach { signal ->
                    TrustChip(signal = signal.copy(detail = signal.displayDetail()))
                }
            }
        }
    }
}

@Composable
private fun TrustChip(signal: TrustSignal) {
    val colors = MaterialTheme.colorScheme
    AssistChip(
        onClick = {},
        enabled = false,
        label = {
            Text(
                text = "${signal.label}: ${signal.detail}",
                color = colors.onSurfaceVariant,
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = colors.surfaceVariant,
            labelColor = colors.onSurfaceVariant,
            disabledContainerColor = colors.surfaceVariant,
            disabledLabelColor = colors.onSurfaceVariant,
        ),
        border = AssistChipDefaults.assistChipBorder(
            enabled = false,
            borderColor = colors.outline,
            disabledBorderColor = colors.outline,
        ),
    )
}

fun Article.licenseLabel(): String =
    trustSignals.firstOrNull { signal ->
        signal.label == "Rights"
    }?.detail?.toLicenseLabel() ?: "Short RSS teaser — not a licence"

private fun TrustSignal.displayDetail(): String =
    if (label.equals("Rights", ignoreCase = true)) detail.toLicenseLabel() else detail

private fun String.toLicenseLabel(): String =
    when (this) {
        "MetadataOnly" -> "Link only (metadata)"
        "RssTeaser", "LicensedSummary" -> "Short RSS teaser — not a licence"
        "PublicDomain" -> "Public domain"
        "PublisherApi" -> "Publisher API"
        else -> this
    }
