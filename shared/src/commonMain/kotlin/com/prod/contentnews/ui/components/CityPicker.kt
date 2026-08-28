package com.prod.contentnews.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.prod.contentnews.core.localization.AppStrings
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.IndiaCityCatalog
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.feedCardInkColor
import com.prod.contentnews.ui.theme.feedCardMutedColor

@Composable
fun CityPicker(
    city: String,
    language: AppLanguage,
    strings: AppStrings,
    onCityChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val suggestions = IndiaCityCatalog.suggestedFor(language).take(8)
    val ink = feedCardInkColor()
    val muted = feedCardMutedColor()
    val accent = feedAccentColor()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = city,
            onValueChange = { onCityChange(it.take(80)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text(strings.cityPlaceholder, color = muted) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent,
                cursorColor = accent,
                focusedLabelColor = accent,
            ),
        )
        Text(
            text = strings.suggestedCities,
            style = MaterialTheme.typography.labelMedium,
            color = muted,
        )
        Column {
            suggestions.forEachIndexed { index, suggestion ->
                val selected = city.equals(suggestion.name, ignoreCase = true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onCityChange(suggestion.name) }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = suggestion.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) accent else ink,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (index < suggestions.lastIndex) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    )
                }
            }
        }
    }
}
