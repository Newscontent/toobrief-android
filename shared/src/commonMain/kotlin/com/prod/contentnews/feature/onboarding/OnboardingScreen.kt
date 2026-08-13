package com.prod.contentnews.feature.onboarding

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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.ImeAction
import com.prod.contentnews.AppDependencies
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.InterestCard
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.ui.components.InterestCardGrid
import com.prod.contentnews.ui.theme.BrandRed
import com.prod.contentnews.ui.theme.BrandRedSoft
import com.prod.contentnews.ui.theme.feedAccentColor
private enum class OnboardingStep {
    Landing,
    Language,
    Region,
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
    var step by remember { mutableStateOf(OnboardingStep.Landing) }
    var selectedInterests by remember {
        mutableStateOf(InterestCard.selectedLabelsFromFavorites(preferences.favoriteTopics))
    }
    var cityDraft by remember { mutableStateOf(preferences.city.orEmpty()) }

    fun finishOnboarding(interests: Set<String>, city: String?) {
        viewModel.completeOnboarding(interests, city)
        onComplete()
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        when (step) {
            OnboardingStep.Landing -> LandingStep(
                onGetStarted = {
                    viewModel.setLanguage(AppLanguage.English)
                    step = OnboardingStep.Region
                },
            )
            OnboardingStep.Language -> {
                // English-only product: skip Hindi / multi-language picker.
                LaunchedEffect(Unit) {
                    viewModel.setLanguage(AppLanguage.English)
                    step = OnboardingStep.Region
                }
            }
            OnboardingStep.Region -> RegionStep(
                selected = preferences.region,
                onSelect = viewModel::setRegion,
                onNext = { step = OnboardingStep.Topics },
            )
            OnboardingStep.Topics -> InterestsStep(
                selectedLabels = selectedInterests,
                onToggle = { label ->
                    selectedInterests = when {
                        label in selectedInterests -> selectedInterests - label
                        selectedInterests.size >= InterestCard.MAX_SELECTION -> selectedInterests
                        else -> selectedInterests + label
                    }
                },
                onDone = { step = OnboardingStep.City },
                onSkip = {
                    finishOnboarding(InterestCard.defaultSkipSelection, cityDraft.trim().ifBlank { null })
                },
            )
            OnboardingStep.City -> CityStep(
                city = cityDraft,
                onCityChange = { cityDraft = it },
                onDone = {
                    finishOnboarding(
                        selectedInterests.ifEmpty { InterestCard.defaultSkipSelection },
                        cityDraft.trim().ifBlank { null },
                    )
                },
                onSkip = {
                    finishOnboarding(
                        selectedInterests.ifEmpty { InterestCard.defaultSkipSelection },
                        null,
                    )
                },
            )
        }
    }
}

@Composable
private fun LandingStep(onGetStarted: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Spacer(modifier = Modifier.height(32.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(BrandRedSoft, Color.White),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text("📱", fontSize = 72.sp)
            }
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = "Get Informed,\nStay Informed",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Your brief news source. Stay updated. Swipe, dive in. Let's start!",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Button(
            onClick = onGetStarted,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BrandRed),
        ) {
            Text("Get Started", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun LanguageStep(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    onNext: () -> Unit,
) {
    OnboardingScaffold(
        title = "Choose your Language",
        subtitle = "अपनी भाषा चुनें",
        actionLabel = "Continue",
        onAction = onNext,
        enabled = true,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SimpleOptionRow(
                label = "English",
                selected = selected == AppLanguage.English,
                onClick = { onSelect(AppLanguage.English) },
            )
            SimpleOptionRow(
                label = "हिंदी",
                selected = selected == AppLanguage.Hindi,
                onClick = { onSelect(AppLanguage.Hindi) },
            )
        }
    }
}

@Composable
private fun RegionStep(
    selected: NewsRegion,
    onSelect: (NewsRegion) -> Unit,
    onNext: () -> Unit,
) {
    OnboardingScaffold(
        title = "Your news region",
        subtitle = "Pick where you want headlines from first.",
        actionLabel = "Continue",
        onAction = onNext,
        enabled = true,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NewsRegion.entries.forEach { region ->
                SimpleOptionRow(
                    label = region.displayName,
                    selected = selected == region,
                    onClick = { onSelect(region) },
                )
            }
        }
    }
}

@Composable
private fun InterestsStep(
    selectedLabels: Set<String>,
    onToggle: (String) -> Unit,
    onDone: () -> Unit,
    onSkip: () -> Unit,
) {
    val accent = feedAccentColor()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "What are you into?",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        )
        Text(
            text = "Pick 3–8 interests for your For You feed.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        val scroll = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scroll),
        ) {
            InterestCardGrid(
                selectedLabels = selectedLabels,
                onToggle = onToggle,
            )
        }
        Text(
            text = "${selectedLabels.size} selected · min ${InterestCard.MIN_SELECTION}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(onClick = onSkip, modifier = Modifier.weight(1f)) {
                Text("Skip")
            }
            Button(
                onClick = onDone,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                enabled = selectedLabels.size >= InterestCard.MIN_SELECTION,
            ) {
                Text("Continue")
            }
        }
    }
}

@Composable
private fun CityStep(
    city: String,
    onCityChange: (String) -> Unit,
    onDone: () -> Unit,
    onSkip: () -> Unit,
) {
    val accent = feedAccentColor()
    OnboardingScaffold(
        title = "Your city (optional)",
        subtitle = "Helps Local News in For You. No GPS — type a city or district.",
        actionLabel = "Start reading",
        onAction = onDone,
        enabled = true,
        secondaryLabel = "Skip",
        onSecondary = onSkip,
    ) {
        OutlinedTextField(
            value = city,
            onValueChange = onCityChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("e.g. Chennai, Pune, Austin") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            shape = RoundedCornerShape(12.dp),
        )
    }
}

@Composable
private fun OnboardingScaffold(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
    enabled: Boolean,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(24.dp))
            content()
        }
        Column {
            if (secondaryLabel != null && onSecondary != null) {
                TextButton(
                    onClick = onSecondary,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(secondaryLabel)
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            Button(
                onClick = onAction,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandRed),
            ) {
                Text(actionLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SimpleOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) BrandRedSoft else MaterialTheme.colorScheme.surface,
            )
            .border(
                width = 1.dp,
                color = if (selected) BrandRed else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = BrandRed,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
