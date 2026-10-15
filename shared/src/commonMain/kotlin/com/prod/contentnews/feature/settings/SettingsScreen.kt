package com.prod.contentnews.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.prod.contentnews.AppDependencies
import com.prod.contentnews.core.localization.LocalizedStrings
import com.prod.contentnews.core.localization.localizedName
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.AppThemeMode
import com.prod.contentnews.core.model.InterestCard
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.TextSizePreference
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.feature.feedback.FeedbackHomeRoute
import com.prod.contentnews.feature.saved.SavedRoute
import com.prod.contentnews.platform.openAppStoreListing
import com.prod.contentnews.ui.components.CityPicker
import com.prod.contentnews.ui.components.InterestCardGrid
import com.prod.contentnews.ui.theme.Dimens
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.feedCanvasColor
import com.prod.contentnews.ui.theme.feedCardSurfaceColor
import com.prod.contentnews.util.SafeExternalUrl

private enum class ProfileSubScreen {
    Appearance,
    Language,
    Reading,
    Feed,
    FocusPacks,
    Legal,
    Options,
}

@Composable
fun SettingsRoute(
    dependencies: AppDependencies,
    onOpenArticle: (String) -> Unit = {},
    onOpenMindFuel: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showNotificationInbox by remember { mutableStateOf(false) }
    var showNotificationSettings by remember { mutableStateOf(false) }
    var showFeedback by remember { mutableStateOf(false) }
    var showSaved by remember { mutableStateOf(false) }
    var subScreen by remember { mutableStateOf<ProfileSubScreen?>(null) }
    var returnToOptions by remember { mutableStateOf(false) }
    val popSubScreen: () -> Unit = {
        if (returnToOptions) {
            subScreen = ProfileSubScreen.Options
            returnToOptions = false
        } else {
            subScreen = null
        }
    }

    val nestedOpen =
        showNotificationSettings || showNotificationInbox || showFeedback || showSaved || subScreen != null
    com.prod.contentnews.PlatformBackHandler(enabled = nestedOpen) {
        when {
            showNotificationSettings -> showNotificationSettings = false
            showNotificationInbox -> showNotificationInbox = false
            showFeedback -> showFeedback = false
            showSaved -> showSaved = false
            else -> popSubScreen()
        }
    }

    if (showFeedback) {
        FeedbackHomeRoute(
            repository = dependencies.feedbackRepository,
            onBack = { showFeedback = false },
            modifier = modifier,
        )
        return
    }
    if (showSaved) {
        SavedRoute(
            dependencies = dependencies,
            onOpenArticle = onOpenArticle,
            onBack = { showSaved = false },
            modifier = modifier,
        )
        return
    }
    if (showNotificationSettings) {
        NotificationSettingsRoute(
            dependencies = dependencies,
            onBack = { showNotificationSettings = false },
            modifier = modifier,
        )
        return
    }
    if (showNotificationInbox) {
        NotificationInboxRoute(
            dependencies = dependencies,
            onBack = { showNotificationInbox = false },
            onManage = {
                showNotificationInbox = false
                showNotificationSettings = true
            },
            onOpenArticle = { articleId ->
                showNotificationInbox = false
                onOpenArticle(articleId)
            },
            modifier = modifier,
        )
        return
    }

    val viewModel: SettingsViewModel = viewModel {
        SettingsViewModel(
            preferencesRepository = dependencies.preferencesRepository,
            authRepository = dependencies.authRepository,
            newsAnalytics = dependencies.newsAnalytics,
            linkAccountSync = {
                // Feed refresh posts /v1/sync with the real deviceId + Firebase ID token.
                dependencies.refreshNews()
            },
            deleteAccountRemote = {
                val remote = dependencies.remoteDataSource ?: return@SettingsViewModel com.prod.contentnews.core.auth.AuthResult(
                    false, errorMessage = "Account deletion is temporarily unavailable.")
                com.prod.contentnews.core.auth.deleteTooBriefAccount(
                    dependencies.authRepository, dependencies.deviceIdProvider(),
                ) { deviceId, token -> remote.deleteAccount(deviceId, token) }
            },
        )
    }
    val preferences by viewModel.preferences.collectAsState(initial = UserNewsPreferences())
    val authUser by viewModel.authUser.collectAsState(initial = null)
    var authError by remember { mutableStateOf<String?>(null) }
    val uriHandler = LocalUriHandler.current
    val canvas = feedCanvasColor()
    val cardSurface = feedCardSurfaceColor()

    when (subScreen) {
        ProfileSubScreen.Appearance -> {
            AppearanceSettingsRoute(
                preferences = preferences,
                onThemeMode = viewModel::setThemeMode,
                onTextSize = viewModel::setTextSize,
                onBack = popSubScreen,
                modifier = modifier,
                canvas = canvas,
                cardSurface = cardSurface,
            )
            return
        }
        ProfileSubScreen.Language -> {
            LanguageSettingsRoute(
                preferences = preferences,
                onLanguage = viewModel::setLanguage,
                onBack = popSubScreen,
                modifier = modifier,
                canvas = canvas,
                cardSurface = cardSurface,
            )
            return
        }
        ProfileSubScreen.Reading -> {
            ReadingPreferencesRoute(
                preferences = preferences,
                onLanguage = viewModel::setLanguage,
                onRegion = viewModel::setRegion,
                onVideoWifiOnly = viewModel::setVideoWifiOnly,
                onBack = popSubScreen,
                modifier = modifier,
                canvas = canvas,
                cardSurface = cardSurface,
            )
            return
        }
        ProfileSubScreen.Feed -> {
            FeedPreferencesRoute(
                viewModel = viewModel,
                preferences = preferences,
                onBack = popSubScreen,
                modifier = modifier,
                canvas = canvas,
                cardSurface = cardSurface,
            )
            return
        }
        ProfileSubScreen.FocusPacks -> {
            com.prod.contentnews.feature.focus.FocusPacksScreen(
                dependencies = dependencies,
                onBack = popSubScreen,
                onOpenArticle = onOpenArticle,
                modifier = modifier,
            )
            return
        }
        ProfileSubScreen.Legal -> {
            LegalSettingsRoute(
                onBack = popSubScreen,
                onOpenUri = { url ->
                    SafeExternalUrl.sanitizeBrowsable(url)?.let { safeUrl ->
                        uriHandler.openUri(safeUrl)
                    }
                },
                modifier = modifier,
                canvas = canvas,
                cardSurface = cardSurface,
            )
            return
        }
        ProfileSubScreen.Options -> {
            OptionsOverviewRoute(
                preferences = preferences,
                onBack = {
                    subScreen = null
                    returnToOptions = false
                },
                onOpen = { destination ->
                    when (destination) {
                        ProfileDestination.Language -> {
                            returnToOptions = true
                            subScreen = ProfileSubScreen.Language
                        }
                        ProfileDestination.Notifications -> {
                            subScreen = null
                            returnToOptions = false
                            showNotificationInbox = true
                        }
                        ProfileDestination.Appearance -> {
                            returnToOptions = true
                            subScreen = ProfileSubScreen.Appearance
                        }
                        ProfileDestination.Reading -> {
                            returnToOptions = true
                            subScreen = ProfileSubScreen.Reading
                        }
                        ProfileDestination.Feed -> {
                            returnToOptions = true
                            subScreen = ProfileSubScreen.Feed
                        }
                        ProfileDestination.FocusPacks -> {
                            returnToOptions = true
                            subScreen = ProfileSubScreen.FocusPacks
                        }
                        ProfileDestination.Legal -> {
                            returnToOptions = true
                            subScreen = ProfileSubScreen.Legal
                        }
                    }
                },
                modifier = modifier,
                canvas = canvas,
                cardSurface = cardSurface,
            )
            return
        }
        null -> Unit
    }

    val unreadCount by dependencies.notificationInbox.notifications.collectAsState(initial = emptyList())
    val unread = unreadCount.count { !it.isRead }
    val interestLabels = remember(preferences.favoriteTopics) {
        InterestCard.selectedLabelsFromFavorites(preferences.favoriteTopics)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(canvas),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item {
            ProfileHomeContent(
                preferences = preferences,
                authUser = authUser,
                authError = authError,
                authRepository = viewModel.authRepository,
                interestLabels = interestLabels,
                unreadNotifications = unread,
                onAuthResult = { result ->
                    authError = if (result.isSuccess) null else result.errorMessage
                    viewModel.onAuthResult(result)
                },
                onSignOut = viewModel::signOut,
                onNavigate = { destination ->
                    when (destination) {
                        ProfileDestination.Language -> subScreen = ProfileSubScreen.Language
                        ProfileDestination.Notifications -> showNotificationInbox = true
                        ProfileDestination.Appearance -> subScreen = ProfileSubScreen.Appearance
                        ProfileDestination.Reading -> subScreen = ProfileSubScreen.Reading
                        ProfileDestination.Feed -> subScreen = ProfileSubScreen.Feed
                        ProfileDestination.FocusPacks -> subScreen = ProfileSubScreen.FocusPacks
                        ProfileDestination.Legal -> subScreen = ProfileSubScreen.Legal
                    }
                },
                onShareApp = {
                    com.prod.contentnews.platform.shareText(
                        title = "TooBrief",
                        text = "TooBrief — AI, careers & current affairs in minutes.\nhttps://toobrief.com",
                    )
                },
                onRateApp = { com.prod.contentnews.platform.requestAppReview() },
                onFeedback = { showFeedback = true },
                onOpenSettingsOverview = { subScreen = ProfileSubScreen.Options },
                onVideoWifiOnly = viewModel::setVideoWifiOnly,
                onOpenMindFuel = onOpenMindFuel,
                onOpenSaved = { showSaved = true },
                onUnfollowPublisher = { id -> viewModel.setPublisherFollowed(id, false) },
                onManageInterests = { subScreen = ProfileSubScreen.Feed },
                onDeleteAccount = { complete ->
                    viewModel.deleteAccount(complete)
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OptionsOverviewRoute(
    preferences: UserNewsPreferences,
    onBack: () -> Unit,
    onOpen: (ProfileDestination) -> Unit,
    modifier: Modifier = Modifier,
    canvas: Color,
    cardSurface: Color,
) {
    val strings = remember(preferences.language) { LocalizedStrings.forLanguage(preferences.language) }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = canvas,
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Dimens.ScreenHorizontal),
        ) {
            ProfileSection(title = "Preferences", cardSurface = cardSurface) {
                ProfileNavRow(
                    icon = Icons.Filled.Language,
                    title = strings.language,
                    subtitle = preferences.language.nativeName,
                    onClick = { onOpen(ProfileDestination.Language) },
                    showDivider = true,
                )
                ProfileNavRow(
                    icon = Icons.Filled.Notifications,
                    title = "Notifications",
                    subtitle = if (preferences.notificationsEnabled) "On" else "Off",
                    onClick = { onOpen(ProfileDestination.Notifications) },
                    showDivider = true,
                )
                ProfileNavRow(
                    icon = Icons.Filled.Palette,
                    title = "Appearance",
                    subtitle = "${preferences.themeMode.name} · ${preferences.textSize.name}",
                    onClick = { onOpen(ProfileDestination.Appearance) },
                    showDivider = true,
                )
                ProfileNavRow(
                    icon = Icons.Filled.MenuBook,
                    title = strings.readingPreferences,
                    subtitle = preferences.region.displayName,
                    onClick = { onOpen(ProfileDestination.Reading) },
                    showDivider = true,
                )
                ProfileNavRow(
                    icon = Icons.Filled.Tune,
                    title = strings.signalPreferences,
                    onClick = { onOpen(ProfileDestination.Feed) },
                    showDivider = false,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageSettingsRoute(
    preferences: UserNewsPreferences,
    onLanguage: (AppLanguage) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    canvas: Color,
    cardSurface: Color,
) {
    val strings = remember(preferences.language) { LocalizedStrings.forLanguage(preferences.language) }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = canvas,
        topBar = {
            TopAppBar(
                title = { Text(strings.language) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Dimens.ScreenHorizontal),
            verticalArrangement = Arrangement.spacedBy(Dimens.SectionSpacing),
            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
        ) {
            item {
                Text(
                    text = strings.chooseLanguageSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                ProfileSection(title = strings.chooseLanguage, cardSurface = cardSurface) {
                    Column {
                        AppLanguage.launchLanguages.forEachIndexed { index, language ->
                            val selected = language == preferences.language
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clickable { onLanguage(language) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = language.nativeName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    )
                                    if (language.nativeName != language.displayName) {
                                        Text(
                                            text = language.displayName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = feedAccentColor(),
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            if (index < AppLanguage.launchLanguages.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppearanceSettingsRoute(
    preferences: UserNewsPreferences,
    onThemeMode: (AppThemeMode) -> Unit,
    onTextSize: (TextSizePreference) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    canvas: Color,
    cardSurface: Color,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = canvas,
        topBar = {
            TopAppBar(
                title = { Text("Appearance") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Dimens.ScreenHorizontal),
            verticalArrangement = Arrangement.spacedBy(Dimens.SectionSpacing),
        ) {
            ProfileSection(title = "Theme & text", cardSurface = cardSurface) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text(
                        text = "Theme",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SegmentedControl(
                        values = AppThemeMode.entries.toList(),
                        selected = preferences.themeMode,
                        label = { it.name },
                        onSelected = onThemeMode,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Text size",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SegmentedControl(
                        values = TextSizePreference.entries.toList(),
                        selected = preferences.textSize,
                        label = { it.name },
                        onSelected = onTextSize,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReadingPreferencesRoute(
    preferences: UserNewsPreferences,
    onLanguage: (AppLanguage) -> Unit,
    onRegion: (NewsRegion) -> Unit,
    onVideoWifiOnly: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    canvas: Color,
    cardSurface: Color,
) {
    val strings = remember(preferences.language) { LocalizedStrings.forLanguage(preferences.language) }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = canvas,
        topBar = {
            TopAppBar(
                title = { Text(strings.readingPreferences) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Dimens.ScreenHorizontal),
            verticalArrangement = Arrangement.spacedBy(Dimens.SectionSpacing),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                ProfileSection(title = strings.language, cardSurface = cardSurface) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text(
                            text = strings.chooseLanguageSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OptionPills(
                            values = AppLanguage.launchLanguages,
                            selected = preferences.language,
                            label = { it.nativeName },
                            onSelected = onLanguage,
                        )
                    }
                }
            }
            item {
                ProfileSection(title = strings.region, cardSurface = cardSurface) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text(
                            text = strings.regionHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OptionPills(
                            values = NewsRegion.entries.toList(),
                            selected = preferences.region,
                            label = { it.localizedName(preferences.language) },
                            onSelected = onRegion,
                        )
                    }
                }
            }
            item {
                ProfileSection(title = "Video", cardSurface = cardSurface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.MinTouch)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Wi-Fi only autoplay",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = if (preferences.videoWifiOnly) {
                                    "Videos play on Wi-Fi only"
                                } else {
                                    "Videos can use mobile data"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = preferences.videoWifiOnly,
                            onCheckedChange = onVideoWifiOnly,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = feedAccentColor(),
                                checkedThumbColor = Color.White,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedPreferencesRoute(
    viewModel: SettingsViewModel,
    preferences: UserNewsPreferences,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    canvas: Color,
    cardSurface: Color,
) {
    val accent = feedAccentColor()
    var publisherId by remember { mutableStateOf("") }
    var keyword by remember { mutableStateOf("") }
    var cityDraft by remember(preferences.city) { mutableStateOf(preferences.city.orEmpty()) }
    var selectedInterests by remember(preferences.favoriteTopics) {
        mutableStateOf(InterestCard.selectedLabelsFromFavorites(preferences.favoriteTopics))
    }
    var filtersExpanded by remember { mutableStateOf(false) }
    var signalFilter by remember { mutableStateOf(SignalPrefFilter.All) }
    val canSave = true
    val strings = remember(preferences.language) { LocalizedStrings.forLanguage(preferences.language) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = canvas,
        topBar = {
            TopAppBar(
                title = { Text(strings.signalPreferences) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            viewModel.setFavoriteInterests(selectedInterests)
                            viewModel.setCity(cityDraft.trim().takeIf { it.isNotEmpty() })
                            onBack()
                        },
                        enabled = canSave,
                    ) {
                        Text("Save", color = if (canSave) accent else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Dimens.ScreenHorizontal),
            verticalArrangement = Arrangement.spacedBy(Dimens.SectionSpacing),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                Text(
                    text = strings.signalPreferences,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                )
                Text(
                    text = "Boost topics you want more of. Mute topics you want less of. Mix learns from this.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 10.dp),
                )
                SignalPrefFilterRow(
                    selected = signalFilter,
                    onSelected = { signalFilter = it },
                    accent = accent,
                )
                Spacer(modifier = Modifier.height(8.dp))
                val visibleCards = filteredSignalCards(
                    filter = signalFilter,
                    selectedLabels = selectedInterests,
                    hiddenCategories = preferences.hiddenCategories,
                )
                if (visibleCards.isEmpty()) {
                    Text(
                        text = "Nothing in this filter yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    visibleCards.forEach { card ->
                        val boosted = card.isBoosted(selectedInterests)
                        val muted = card.isMuted(preferences.hiddenCategories)
                        SignalInterestRow(
                            card = card,
                            boosted = boosted,
                            muted = muted,
                            accent = accent,
                            onBoost = {
                                card.categories.forEach { category ->
                                    viewModel.setCategoryHidden(category, false)
                                }
                                selectedInterests = if (boosted) {
                                    selectedInterests - card.label
                                } else {
                                    selectedInterests + card.label
                                }
                            },
                            onMute = {
                                if (muted) {
                                    card.categories.forEach { category ->
                                        viewModel.setCategoryHidden(category, false)
                                    }
                                } else {
                                    selectedInterests = selectedInterests - card.label
                                    card.categories.forEach { category ->
                                        viewModel.setCategoryHidden(category, true)
                                    }
                                }
                            },
                        )
                    }
                }
                Text(
                    text = "${selectedInterests.size} boosted · ${
                        InterestCard.onboardingCards.count { it.isMuted(preferences.hiddenCategories) }
                    } muted",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                )
            }
            item {
                ProfileSection(title = "Your city", cardSurface = cardSurface) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text(
                            text = strings.yourCitySubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        CityPicker(
                            city = cityDraft,
                            language = preferences.language,
                            strings = LocalizedStrings.forLanguage(preferences.language),
                            onCityChange = { cityDraft = it.take(80) },
                        )
                    }
                }
            }
            item {
                ProfileSection(title = "Filters", cardSurface = cardSurface) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { filtersExpanded = !filtersExpanded }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Hide topics & blocks",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = "Advanced filters",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = if (filtersExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (filtersExpanded) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            )
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                Text(
                                    text = "Hide categories",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                viewModel.localPriorityCategories.forEach { category ->
                                    val hidden = category in preferences.hiddenCategories
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = category.displayName,
                                            modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                        Switch(
                                            checked = hidden,
                                            onCheckedChange = { viewModel.setCategoryHidden(category, it) },
                                            colors = SwitchDefaults.colors(
                                                checkedTrackColor = accent,
                                                checkedThumbColor = Color.White,
                                            ),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Block publishers & keywords",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Hide exact matches from your feed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                BlockInput(
                                    value = publisherId,
                                    onValueChange = { publisherId = it },
                                    label = "Publisher name",
                                    onAdd = {
                                        viewModel.blockPublisher(publisherId)
                                        publisherId = ""
                                    },
                                )
                                ChipList(
                                    values = preferences.blockedPublisherIds,
                                    onRemove = viewModel::unblockPublisher,
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                BlockInput(
                                    value = keyword,
                                    onValueChange = { keyword = it },
                                    label = "Keyword",
                                    onAdd = {
                                        viewModel.blockKeyword(keyword)
                                        keyword = ""
                                    },
                                )
                                ChipList(
                                    values = preferences.blockedKeywords,
                                    onRemove = viewModel::unblockKeyword,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LegalSettingsRoute(
    onBack: () -> Unit,
    onOpenUri: (String) -> Unit,
    modifier: Modifier = Modifier,
    canvas: Color,
    cardSurface: Color,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = canvas,
        topBar = {
            TopAppBar(
                title = { Text("Legal") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Dimens.ScreenHorizontal),
        ) {
            ProfileSection(title = "Policies", cardSurface = cardSurface) {
                ProfileNavRow(
                    icon = Icons.Filled.Security,
                    title = "Privacy policy",
                    onClick = { onOpenUri(LegalUrls.PRIVACY_POLICY) },
                    showDivider = true,
                )
                ProfileNavRow(
                    icon = Icons.Filled.Article,
                    title = "Terms of service",
                    onClick = { onOpenUri(LegalUrls.TERMS_OF_SERVICE) },
                    showDivider = true,
                )
                ProfileNavRow(
                    icon = Icons.Filled.Gavel,
                    title = "Copyright & takedown",
                    subtitle = "Publisher rights and removal requests",
                    onClick = { onOpenUri(LegalUrls.COPYRIGHT_POLICY) },
                    showDivider = true,
                )
                ProfileNavRow(
                    icon = Icons.Filled.Gavel,
                    title = "Grievance officer",
                    subtitle = "IT Rules complaints",
                    onClick = { onOpenUri(LegalUrls.GRIEVANCE_OFFICER) },
                    showDivider = true,
                )
                ProfileNavRow(
                    icon = Icons.Filled.Article,
                    title = "Content guidelines",
                    onClick = { onOpenUri(LegalUrls.CONTENT_GUIDELINES) },
                    showDivider = true,
                )
                ProfileNavRow(
                    icon = Icons.Filled.Article,
                    title = "Disclaimer",
                    onClick = { onOpenUri(LegalUrls.DISCLAIMER) },
                    showDivider = true,
                )
                ProfileNavRow(
                    icon = Icons.Filled.Gavel,
                    title = "Report content",
                    subtitle = "Request a takedown",
                    onClick = { onOpenUri(LegalUrls.CONTENT_TAKEDOWN) },
                    showDivider = false,
                )
            }
        }
    }
}

@Composable
private fun ProfileSection(
    title: String,
    cardSurface: Color,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp),
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.CardRadius),
            color = cardSurface,
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun ProfileNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    showDivider: Boolean,
) {
    val accent = feedAccentColor()
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 52.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
        }
    }
}

@Composable
private fun <T> SegmentedControl(
    values: List<T>,
    selected: T,
    label: (T) -> String,
    onSelected: (T) -> Unit,
) {
    val accent = feedAccentColor()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        values.forEach { value ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) accent else Color.Transparent)
                    .clickable { onSelected(value) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label(value),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> OptionPills(
    values: List<T>,
    selected: T,
    label: (T) -> String,
    onSelected: (T) -> Unit,
) {
    val accent = feedAccentColor()
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        values.forEach { value ->
            val isSelected = value == selected
            Surface(
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .clickable { onSelected(value) },
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) accent else MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Text(
                    text = label(value),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) {
                        Color.White
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun BlockInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    onAdd: () -> Unit,
) {
    val accent = feedAccentColor()
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(Dimens.FieldRadius),
        )
        Button(
            onClick = onAdd,
            enabled = value.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = accent),
            shape = RoundedCornerShape(Dimens.FieldRadius),
            modifier = Modifier.heightIn(min = Dimens.MinTouch),
        ) {
            Text("Add")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipList(
    values: Set<String>,
    onRemove: (String) -> Unit,
) {
    if (values.isEmpty()) return
    Spacer(modifier = Modifier.height(8.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        values.sorted().forEach { value ->
            Surface(
                modifier = Modifier.clickable { onRemove(value) },
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Text(
                    text = "$value  ×",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

object LegalUrls {
    const val PRIVACY_POLICY = "https://toobrief.com/privacy"
    const val TERMS_OF_SERVICE = "https://toobrief.com/terms"
    const val COPYRIGHT_POLICY = "https://toobrief.com/copyright"
    const val GRIEVANCE_OFFICER = "https://toobrief.com/grievance"
    const val CONTENT_GUIDELINES = "https://toobrief.com/content"
    const val DISCLAIMER = "https://toobrief.com/disclaimer"
    const val CONTENT_TAKEDOWN = "mailto:legal@toobrief.com?subject=TooBrief%20takedown"
}
