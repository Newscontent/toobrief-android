package com.prod.contentnews.feature.onboarding

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.prod.contentnews.AppDependencies
import com.prod.contentnews.core.localization.AppStrings
import com.prod.contentnews.core.localization.LocalizedStrings
import com.prod.contentnews.core.localization.localizedName
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.IndiaCityCatalog
import com.prod.contentnews.core.model.InterestCard
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.core.model.onboardingOrder
import com.prod.contentnews.ui.components.CityPicker
import com.prod.contentnews.ui.components.InterestCardGrid
import com.prod.contentnews.ui.theme.AccentSoft
import com.prod.contentnews.ui.theme.AccentSoftDark
import com.prod.contentnews.ui.theme.BrandRedSoft
import com.prod.contentnews.ui.theme.FeedCanvasDark
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.relativeLuminance

private enum class OnboardingStep {
    Country,
    Topics,
    City,
}

@Composable
fun OnboardingRoute(
    dependencies: AppDependencies,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: OnboardingViewModel = viewModel {
        OnboardingViewModel(preferencesRepository = dependencies.preferencesRepository)
    }
    val preferences by viewModel.preferences.collectAsState(initial = UserNewsPreferences())
    val strings = remember(preferences.language) { LocalizedStrings.forLanguage(preferences.language) }
    var step by remember { mutableStateOf(OnboardingStep.Country) }
    var countryDraft by remember { mutableStateOf(NewsRegion.India) }
    var selectedInterests by remember {
        mutableStateOf(
            InterestCard.selectedLabelsFromFavorites(preferences.favoriteTopics)
                .ifEmpty { setOf(InterestCard.Trending.label) },
        )
    }
    var cityDraft by remember { mutableStateOf(preferences.city.orEmpty()) }
    val finishNow = rememberUpdatedState {
        val interests = selectedInterests.ifEmpty { InterestCard.defaultSkipSelection }
        val city = cityDraft.trim().takeIf { it.isNotEmpty() }
        if (city != null) {
            viewModel.setCity(city)
        }
        viewModel.completeOnboarding(interests, city)
        onComplete()
    }

    OnboardingCanvas(modifier = modifier) {
        Column(modifier = Modifier.fillMaxSize()) {
            StepDots(
                current = step.ordinal,
                total = OnboardingStep.entries.size,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
            )
            Box(modifier = Modifier.weight(1f)) {
                when (step) {
                    OnboardingStep.Country -> CountryStep(
                        selected = countryDraft,
                        language = preferences.language,
                        strings = strings,
                        onSelect = { region ->
                            countryDraft = region
                            viewModel.setRegion(region)
                        },
                        onNext = { step = OnboardingStep.Topics },
                    )
                    OnboardingStep.Topics -> InterestsStep(
                        selectedLabels = selectedInterests,
                        language = preferences.language,
                        strings = strings,
                        onToggle = { label ->
                            selectedInterests = when {
                                label in selectedInterests -> selectedInterests - label
                                selectedInterests.size >= InterestCard.MAX_SELECTION -> selectedInterests
                                else -> selectedInterests + label
                            }
                        },
                        onDone = { step = OnboardingStep.City },
                        onSkip = {
                            selectedInterests = InterestCard.defaultSkipSelection
                            step = OnboardingStep.City
                        },
                    )
                    OnboardingStep.City -> CityStep(
                        city = cityDraft,
                        language = preferences.language,
                        strings = strings,
                        showLocalBoost = countryDraft == NewsRegion.India,
                        onCityChange = { cityDraft = it },
                        onSkip = { finishNow.value() },
                        onDone = { finishNow.value() },
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingCanvas(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val dark = MaterialTheme.colorScheme.background.relativeLuminance() < 0.5f
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (dark) {
                        listOf(FeedCanvasDark, AccentSoftDark)
                    } else {
                        listOf(Color(0xFFF8FBFA), AccentSoft.copy(alpha = 0.55f), Color(0xFFEEF6F4))
                    },
                ),
            ),
    ) {
        content()
    }
}

@Composable
private fun StepDots(
    current: Int,
    total: Int,
    modifier: Modifier = Modifier,
) {
    val accent = feedAccentColor()
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(total) { index ->
            val active = index <= current
            Box(
                modifier = Modifier
                    .height(8.dp)
                    .width(if (index == current) 22.dp else 8.dp)
                    .clip(CircleShape)
                    .background(
                        if (active) accent else MaterialTheme.colorScheme.outlineVariant,
                    ),
            )
            if (index < total - 1) {
                Spacer(modifier = Modifier.width(6.dp))
            }
        }
    }
}

@Composable
private fun PrimaryPillButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = feedAccentColor()
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .shadow(if (enabled) 8.dp else 0.dp, CircleShape, clip = false),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = accent,
            disabledContainerColor = accent.copy(alpha = 0.35f),
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
    ) {
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}

@Composable
private fun CountryStep(
    selected: NewsRegion,
    language: AppLanguage,
    strings: AppStrings,
    onSelect: (NewsRegion) -> Unit,
    onNext: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = strings.chooseCountry,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = strings.chooseCountrySubtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NewsRegion.onboardingOrder().forEach { region ->
                CountryCard(
                    region = region,
                    language = language,
                    selected = selected == region,
                    featured = region == NewsRegion.India,
                    onClick = { onSelect(region) },
                )
            }
        }
        PrimaryPillButton(
            label = strings.continueLabel,
            onClick = onNext,
            enabled = true,
            modifier = Modifier.padding(vertical = 16.dp),
        )
    }
}

@Composable
private fun CountryCard(
    region: NewsRegion,
    language: AppLanguage,
    selected: Boolean,
    featured: Boolean,
    onClick: () -> Unit,
) {
    val accent = feedAccentColor()
    val scale by animateFloatAsState(if (selected) 1.02f else 1f)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(if (featured) 22.dp else 18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(if (featured) 22.dp else 18.dp),
        color = if (selected) BrandRedSoft else MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        shadowElevation = if (featured || selected) 6.dp else 2.dp,
    ) {
        Row(
            modifier = Modifier
                .border(
                    width = if (selected) 2.dp else 0.dp,
                    color = if (selected) accent else Color.Transparent,
                    shape = RoundedCornerShape(if (featured) 22.dp else 18.dp),
                )
                .padding(horizontal = 16.dp, vertical = if (featured) 18.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = region.localizedName(language),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = region.displayName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(accent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun InterestsStep(
    selectedLabels: Set<String>,
    language: AppLanguage,
    strings: AppStrings,
    onToggle: (String) -> Unit,
    onDone: () -> Unit,
    onSkip: () -> Unit,
) {
    val canContinue = InterestCard.selectionSatisfiesMinimum(selectedLabels)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = strings.whatAreYouInto,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        )
        Text(
            text = strings.pickInterests,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            InterestCardGrid(
                selectedLabels = selectedLabels,
                onToggle = onToggle,
                language = language,
                cards = InterestCard.onboardingCards,
            )
        }
        Text(
            text = when {
                InterestCard.Trending.label in selectedLabels && selectedLabels.size == 1 ->
                    "Trending selected · ready"
                else -> "${selectedLabels.size} selected"
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onSkip, modifier = Modifier.weight(1f)) {
                Text(strings.skip, fontWeight = FontWeight.Medium)
            }
            PrimaryPillButton(
                label = strings.continueLabel,
                onClick = onDone,
                enabled = canContinue,
                modifier = Modifier.weight(1.4f),
            )
        }
    }
}

@Composable
private fun CityStep(
    city: String,
    language: AppLanguage,
    strings: AppStrings,
    showLocalBoost: Boolean,
    onCityChange: (String) -> Unit,
    onSkip: () -> Unit,
    onDone: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = strings.yourCity,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        )
        Text(
            text = if (showLocalBoost) {
                strings.yourCitySubtitle
            } else {
                "Optional. Skip if you prefer a national Trending feed."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(16.dp))
        if (showLocalBoost) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                CityPicker(
                    city = city,
                    language = language,
                    strings = strings,
                    onCityChange = onCityChange,
                )
            }
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }
        Column(
            modifier = Modifier.padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PrimaryPillButton(
                label = strings.skip,
                onClick = onSkip,
                enabled = true,
            )
            if (showLocalBoost && city.isNotBlank()) {
                TextButton(
                    onClick = onDone,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(strings.continueLabel, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
