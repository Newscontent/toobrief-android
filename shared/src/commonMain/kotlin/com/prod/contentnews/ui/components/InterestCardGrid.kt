package com.prod.contentnews.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prod.contentnews.core.localization.localizedLabel
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.InterestCard
import com.prod.contentnews.ui.theme.Dimens
import com.prod.contentnews.ui.theme.accentSoftColor
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.feedCardInkColor

@Composable
fun InterestCardCell(
    card: InterestCard,
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = card.label,
) {
    val accent = feedAccentColor()
    val ink = feedCardInkColor()
    val soft = accentSoftColor()
    val shape = RoundedCornerShape(Dimens.ChipRadius)
    val fill = if (selected) soft else MaterialTheme.colorScheme.surface
    val borderColor = if (selected) {
        accent.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    }
    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(fill)
            .border(width = 1.dp, color = borderColor, shape = shape)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = 14.dp, vertical = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) accent else ink,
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
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        cards.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
