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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArticleTrustPanel(
    article: Article,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Source: ${article.publisher.name}",
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
        )
        val licenseLabel = article.licenseLabel()
        if (licenseLabel.contains("metadata", ignoreCase = true) ||
            licenseLabel.contains("link only", ignoreCase = true)
        ) {
            Text(
                text = "Headline and link only — tap below to read the full story at the publisher.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
        if (article.trustSignals.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                article.trustSignals
                    .filterNot { signal ->
                        signal.label.equals("Rights", ignoreCase = true) ||
                            signal.detail.contains("Licensed", ignoreCase = true)
                    }
                    .forEach { signal ->
                        TrustChip(signal = signal)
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
    }?.detail?.toLicenseLabel() ?: "Licensed summary"

private fun String.toLicenseLabel(): String =
    when (this) {
        "MetadataOnly" -> "Link only (metadata)"
        "LicensedSummary" -> "Licensed summary"
        "PublicDomain" -> "Public domain"
        "PublisherApi" -> "Publisher API"
        else -> this
    }
