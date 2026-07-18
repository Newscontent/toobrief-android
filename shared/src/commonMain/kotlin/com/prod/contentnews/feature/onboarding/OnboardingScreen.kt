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
import com.prod.contentnews.core.model.FeedHub
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.ui.components.StartupLoadingScreen
import com.prod.contentnews.ui.theme.BrandRed
import com.prod.contentnews.ui.theme.BrandRedSoft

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
    var selectedTopics by remember {
        mutableStateOf(
            preferences.favoriteTopics
                .mapNotNull { FeedHub.fromDisplayName(it)?.displayName }
                .toSet()
                .ifEmpty { FeedHub.defaultOnboardingSelection },
        )
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        when (step) {
            OnboardingStep.Splash -> StartupLoadingScreen(
                onFinished = { step = OnboardingStep.Landing },
            )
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
                hubs = FeedHub.entries,
                selectedTopics = selectedTopics,
                onToggleTopic = { topic ->
                    selectedTopics = if (topic in selectedTopics) {
                        selectedTopics - topic
                    } else {
                        selectedTopics + topic
                    }
                },
                onSelectAll = {
                    selectedTopics = FeedHub.entries.map { it.displayName }.toSet()
                },
                onDone = {
                    viewModel.completeOnboarding(selectedTopics)
                    onComplete()
                },
                onSkip = {
                    viewModel.completeOnboarding(FeedHub.defaultOnboardingSelection)
                    onComplete()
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
private fun TopicsStep(
    hubs: List<FeedHub>,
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
                    text = "What do you want updates on?",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "Pick hubs — you get all stories in each one.",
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
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(hubs) { hub ->
                val selected = hub.displayName in selectedTopics
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (selected) BrandRed else MaterialTheme.colorScheme.surfaceVariant,
                        )
                        .border(
                            width = if (selected) 0.dp else 1.dp,
                            color = if (selected) Color.Transparent else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(14.dp),
                        )
                        .clickable { onToggleTopic(hub.displayName) }
                        .padding(12.dp),
                ) {
                    Column {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        Text(
                            text = hub.displayName,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = hub.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) {
                                Color.White.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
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
                enabled = selectedTopics.size >= 2,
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
