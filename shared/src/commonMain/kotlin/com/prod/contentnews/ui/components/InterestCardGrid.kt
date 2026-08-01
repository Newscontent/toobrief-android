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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prod.contentnews.core.model.InterestCard
import com.prod.contentnews.ui.theme.feedAccentColor

@Composable
fun InterestCardCell(
    card: InterestCard,
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = feedAccentColor()
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) accent else MaterialTheme.colorScheme.surfaceVariant,
            )
            .border(
                width = if (selected) 0.dp else 1.dp,
                color = if (selected) Color.Transparent else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onToggle)
            .padding(14.dp),
    ) {
        Column {
            Text(text = card.emoji, fontSize = 22.sp)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = card.label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
            )
        }
    }
}

/** Non-lazy 2-column grid safe to embed inside LazyColumn. */
@Composable
fun InterestCardGrid(
    selectedLabels: Set<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    maxSelection: Int = InterestCard.MAX_SELECTION,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        InterestCard.entries.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { card ->
                    val selected = card.label in selectedLabels
                    InterestCardCell(
                        card = card,
                        selected = selected,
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
