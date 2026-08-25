package com.prod.contentnews.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.prod.contentnews.core.localization.AppStrings
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.IndiaCityCatalog
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CityPicker(
    city: String,
    language: AppLanguage,
    strings: AppStrings,
    onCityChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val suggestions = IndiaCityCatalog.suggestedFor(language).take(12)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = city,
            onValueChange = { onCityChange(it.take(80)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text(strings.cityPlaceholder) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            shape = RoundedCornerShape(12.dp),
        )
        Text(
            text = strings.suggestedCities,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            suggestions.forEach { suggestion ->
                val selected = city.equals(suggestion.name, ignoreCase = true)
                FilterChip(
                    selected = selected,
                    onClick = { onCityChange(suggestion.name) },
                    label = { Text("${suggestion.name}") },
                    modifier = Modifier.padding(end = 0.dp),
                )
            }
        }
    }
}
