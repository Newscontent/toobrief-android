package com.prod.contentnews.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prod.contentnews.core.localization.localizedLabel
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.InterestCard
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.relativeLuminance

@Composable
fun InterestCardCell(
    card: InterestCard,
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = card.label,
) {
    val accent = feedAccentColor()
    val dark = MaterialTheme.colorScheme.background.relativeLuminance() < 0.5f
    val idleFill = if (dark) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
    }
    val fill = if (selected) accent.copy(alpha = if (dark) 0.22f else 0.14f) else idleFill
    val borderColor = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val ink = if (selected) {
        if (dark) Color.White else MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(fill)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = ink,
            maxLines = 2,
        )
    }
}

/** Non-lazy 2-column grid safe to embed inside LazyColumn. */
@Composable
fun InterestCardGrid(
    selectedLabels: Set<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    maxSelection: Int = InterestCard.MAX_SELECTION,
    language: AppLanguage = AppLanguage.English,
    cards: List<InterestCard> = InterestCard.onboardingCards,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        cards.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { card ->
                    val selected = card.label in selectedLabels
                    InterestCardCell(
                        card = card,
                        selected = selected,
                        label = card.localizedLabel(language),
                        onToggle = {
                            when {
                                selected -> onToggle(card.label)
                                selectedLabels.size < maxSelection -> onToggle(card.label)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (row.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
