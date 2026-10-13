package com.prod.contentnews.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.prod.contentnews.AppDependencies
import com.prod.contentnews.core.localization.AppStrings
import com.prod.contentnews.core.localization.LocalizedStrings
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.InterestCard
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.platform.rememberNotificationPermissionRequester
import com.prod.contentnews.ui.components.CityPicker
import com.prod.contentnews.ui.components.InterestCardGrid
import com.prod.contentnews.ui.theme.Dimens
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.feedCanvasColor
import com.prod.contentnews.ui.theme.feedCardInkColor
import com.prod.contentnews.ui.theme.feedCardMutedColor

private enum class OnboardingPhase {
    Welcome,
    Setup,
}

private enum class OnboardingStep {
    Language,
    Topics,
    City,
}

private val OnboardingRowMin = 56.dp
private val CtaRadius = RoundedCornerShape(Dimens.FieldRadius)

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
    var phase by remember { mutableStateOf(OnboardingPhase.Welcome) }
    var step by remember { mutableStateOf(OnboardingStep.Language) }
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
    val requestNotifications = rememberNotificationPermissionRequester { granted ->
        viewModel.setNotificationsEnabled(granted)
    }
    val canvas = feedCanvasColor()
    val ink = feedCardInkColor()
    val muted = feedCardMutedColor()

    if (phase == OnboardingPhase.Welcome) {
        WelcomeIntroScreen(
            onFinished = { phase = OnboardingPhase.Setup },
            onRequestNotifications = requestNotifications,
            modifier = modifier,
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(canvas),
    ) {
        Text(
            text = "TooBrief",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = ink,
            modifier = Modifier.padding(horizontal = Dimens.ScreenHorizontal, vertical = 14.dp),
        )
        StepTheatre(
            current = step.ordinal + 1,
            total = OnboardingStep.entries.size,
            labelTemplate = strings.onboardingStepOf,
            muted = muted,
            modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
        )
        Box(modifier = Modifier.weight(1f)) {
            when (step) {
                OnboardingStep.Language -> LanguageStep(
                    selected = preferences.language,
                    strings = strings,
                    ink = ink,
                    muted = muted,
                    onSelect = viewModel::setLanguage,
                    onNext = { step = OnboardingStep.Topics },
                )
                OnboardingStep.Topics -> InterestsStep(
                    selectedLabels = selectedInterests,
                    language = preferences.language,
                    strings = strings,
                    ink = ink,
                    muted = muted,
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
                    showLocalBoost = true,
                    ink = ink,
                    muted = muted,
                    onCityChange = { cityDraft = it },
                    onSkip = { finishNow.value() },
                    onDone = { finishNow.value() },
                )
            }
        }
    }
}

@Composable
private fun StepTheatre(
    current: Int,
    total: Int,
    labelTemplate: String,
    muted: Color,
    modifier: Modifier = Modifier,
) {
    val accent = feedAccentColor()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.ScreenHorizontal),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            repeat(total) { index ->
                val filled = index < current
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (filled) accent else muted.copy(alpha = 0.22f)),
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = labelTemplate
                .replace("%1\$d", current.toString())
                .replace("%2\$d", total.toString()),
            style = MaterialTheme.typography.labelMedium,
            color = muted,
        )
    }
}

@Composable
private fun StepLabel(
    current: Int,
    total: Int,
    labelTemplate: String,
    muted: Color,
    modifier: Modifier = Modifier,
) {
    StepTheatre(
        current = current,
        total = total,
        labelTemplate = labelTemplate,
        muted = muted,
        modifier = modifier,
    )
}

@Composable
private fun PrimaryCta(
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
            .heightIn(min = OnboardingRowMin),
        shape = CtaRadius,
        colors = ButtonDefaults.buttonColors(
            containerColor = accent,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = accent.copy(alpha = 0.35f),
            disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun LanguageStep(
    selected: AppLanguage,
    strings: AppStrings,
    ink: Color,
    muted: Color,
    onSelect: (AppLanguage) -> Unit,
    onNext: () -> Unit,
) {
    val accent = feedAccentColor()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Dimens.ScreenHorizontal),
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = strings.language,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = ink,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = strings.chooseLanguageSubtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = muted,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .selectableGroup()
                .verticalScroll(rememberScrollState()),
        ) {
            AppLanguage.launchLanguages.forEachIndexed { index, language ->
                LanguageRow(
                    language = language,
                    selected = selected == language,
                    ink = ink,
                    muted = muted,
                    accent = accent,
                    onClick = { onSelect(language) },
                )
                if (index < AppLanguage.launchLanguages.lastIndex) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    )
                }
            }
        }
        PrimaryCta(
            label = strings.continueLabel,
            onClick = onNext,
            enabled = true,
            modifier = Modifier.padding(vertical = 16.dp),
        )
    }
}

@Composable
private fun LanguageRow(
    language: AppLanguage,
    selected: Boolean,
    ink: Color,
    muted: Color,
    accent: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = OnboardingRowMin)
            .clip(RoundedCornerShape(Dimens.ChipRadius))
            .background(if (selected) accent.copy(alpha = 0.12f) else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = language.nativeName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) accent else ink,
            )
            Text(
                text = language.displayName,
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun InterestsStep(
    selectedLabels: Set<String>,
    language: AppLanguage,
    strings: AppStrings,
    ink: Color,
    muted: Color,
    onToggle: (String) -> Unit,
    onDone: () -> Unit,
    onSkip: () -> Unit,
) {
    val canContinue = InterestCard.selectionSatisfiesMinimum(selectedLabels)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Dimens.ScreenHorizontal),
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = strings.whatAreYouInto,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = ink,
        )
        Text(
            text = strings.pickInterests,
            style = MaterialTheme.typography.bodyMedium,
            color = muted,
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
                    strings.interestsSelectedReady
                else -> strings.interestsSelectedCount.replace(
                    "%1\$d",
                    selectedLabels.size.toString(),
                )
            },
            style = MaterialTheme.typography.labelMedium,
            color = muted,
            modifier = Modifier.padding(top = 8.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onSkip) {
                Text(strings.skip, fontWeight = FontWeight.Medium, color = muted)
            }
            PrimaryCta(
                label = strings.continueLabel,
                onClick = onDone,
                enabled = canContinue,
                modifier = Modifier.weight(1f),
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
    ink: Color,
    muted: Color,
    onCityChange: (String) -> Unit,
    onSkip: () -> Unit,
    onDone: () -> Unit,
) {
    val canContinue = !showLocalBoost || city.isNotBlank()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Dimens.ScreenHorizontal),
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = strings.yourCity,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = ink,
        )
        Text(
            text = if (showLocalBoost) strings.yourCitySubtitle else strings.cityOptionalNational,
            style = MaterialTheme.typography.bodyMedium,
            color = muted,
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
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PrimaryCta(
                label = strings.continueLabel,
                onClick = onDone,
                enabled = canContinue,
            )
            TextButton(
                onClick = onSkip,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(strings.skip, fontWeight = FontWeight.Medium, color = muted)
            }
        }
    }
}
