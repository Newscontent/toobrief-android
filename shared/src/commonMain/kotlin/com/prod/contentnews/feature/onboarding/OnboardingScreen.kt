package com.prod.contentnews.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.prod.contentnews.AppDependencies
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.LaunchCatalog
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.ui.theme.BrandRed
import com.prod.contentnews.ui.theme.BrandRedSoft
import kotlinx.coroutines.delay

private enum class OnboardingStep {
    Splash,
    Landing,
    Language,
    Region,
    Topics,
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
    var step by remember { mutableStateOf(OnboardingStep.Splash) }
    var selectedTopics by remember { mutableStateOf(preferences.favoriteTopics) }

    LaunchedEffect(Unit) {
        delay(1_400)
        if (step == OnboardingStep.Splash) {
            step = OnboardingStep.Landing
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        when (step) {
            OnboardingStep.Splash -> SplashStep()
            OnboardingStep.Landing -> LandingStep(
                onGetStarted = { step = OnboardingStep.Language },
            )
            OnboardingStep.Language -> LanguageStep(
                selected = preferences.language,
                onSelect = viewModel::setLanguage,
                onNext = { step = OnboardingStep.Region },
            )
            OnboardingStep.Region -> RegionStep(
                selected = preferences.region,
                onSelect = viewModel::setRegion,
                onNext = { step = OnboardingStep.Topics },
            )
            OnboardingStep.Topics -> TopicsStep(
                topics = LaunchCatalog.supportedCategories.map { it.displayName },
                selectedTopics = selectedTopics,
                onToggleTopic = { topic ->
                    selectedTopics = if (topic in selectedTopics) {
                        selectedTopics - topic
                    } else {
                        selectedTopics + topic
                    }
                },
                onSelectAll = {
                    selectedTopics = LaunchCatalog.supportedCategories.map { it.displayName }.toSet()
                },
                onDone = {
                    viewModel.completeOnboarding(selectedTopics)
                    onComplete()
                },
                onSkip = {
                    viewModel.completeOnboarding(emptySet())
                    onComplete()
                },
            )
        }
    }
}

@Composable
private fun SplashStep() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(BrandRed),
                contentAlignment = Alignment.Center,
            ) {
                Text("•••\n•••\n•••", color = Color.White, fontSize = 10.sp, lineHeight = 12.sp)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "ContentNews",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = "stay informed",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LanguageChip(
                label = "English",
                selected = selected == AppLanguage.English,
                onClick = { onSelect(AppLanguage.English) },
                modifier = Modifier.weight(1f),
            )
            LanguageChip(
                label = "हिंदी",
                selected = selected == AppLanguage.Hindi,
                onClick = { onSelect(AppLanguage.Hindi) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NewsRegion.entries.forEach { region ->
                LanguageChip(
                    label = region.displayName,
                    selected = selected == region,
                    onClick = { onSelect(region) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopicsStep(
    topics: List<String>,
    selectedTopics: Set<String>,
    onToggleTopic: (String) -> Unit,
    onSelectAll: () -> Unit,
    onDone: () -> Unit,
    onSkip: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(modifier = Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "What Topics Interest You?",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "Select 3–5 topics or more to personalize your feed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onSelectAll) {
                Text("Select all")
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(topics) { topic ->
                val selected = topic in selectedTopics
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (selected) BrandRedSoft else MaterialTheme.colorScheme.surfaceVariant,
                        )
                        .border(
                            width = if (selected) 2.dp else 0.dp,
                            color = if (selected) BrandRed else Color.Transparent,
                            shape = RoundedCornerShape(14.dp),
                        )
                        .clickable { onToggleTopic(topic) }
                        .padding(12.dp),
                ) {
                    Column {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = BrandRed,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = topic,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            maxLines = 2,
                        )
                    }
                }
            }
        }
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
                colors = ButtonDefaults.buttonColors(containerColor = BrandRed),
                enabled = selectedTopics.size >= 3,
            ) {
                Text("Done")
            }
        }
    }
}

@Composable
private fun OnboardingScaffold(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
    enabled: Boolean,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Spacer(modifier = Modifier.height(24.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(24.dp))
            content()
        }
        Button(
            onClick = onAction,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = BrandRed),
        ) {
            Text(actionLabel)
        }
    }
}

@Composable
private fun LanguageChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = if (selected) BrandRedSoft else MaterialTheme.colorScheme.surfaceVariant,
        border = if (selected) {
            androidx.compose.foundation.BorderStroke(2.dp, BrandRed)
        } else {
            null
        },
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}
