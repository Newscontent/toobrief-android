package com.prod.contentnews.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prod.contentnews.core.domain.UserPreferencesRepository
import com.prod.contentnews.core.auth.AuthRepository
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.AppThemeMode
import com.prod.contentnews.core.model.InterestCard
import com.prod.contentnews.core.model.LaunchCatalog
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.TextSizePreference
import com.prod.contentnews.core.network.NewsAnalytics
import com.prod.contentnews.core.network.NoOpNewsAnalytics
import com.prod.contentnews.push.FcmTopicManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    val authRepository: AuthRepository,
    private val newsAnalytics: NewsAnalytics = NoOpNewsAnalytics,
    private val linkAccountSync: (suspend () -> Unit)? = null,
    private val deleteAccountRemote: (suspend () -> com.prod.contentnews.core.auth.AuthResult)? = null,
) : ViewModel() {
    val preferences = preferencesRepository.preferences
    val categories = LaunchCatalog.supportedCategories
    val localPriorityCategories = LaunchCatalog.localPriorityCategories
    val authUser = authRepository.getAuthState()

    fun onAuthResult(result: com.prod.contentnews.core.auth.AuthResult) {
        if (!result.isSuccess) return
        viewModelScope.launch {
            runCatching { linkAccountSync?.invoke() }
        }
    }

    fun deleteAccount(onDone: (com.prod.contentnews.core.auth.AuthResult) -> Unit) {
        viewModelScope.launch {
            val result = try {
                deleteAccountRemote?.invoke() ?: com.prod.contentnews.core.auth.AuthResult(false,
                    errorMessage = "Account deletion is temporarily unavailable.")
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
              catch (e: Exception) { com.prod.contentnews.core.auth.AuthResult(false,
                    errorMessage = "Could not finish deletion. Please check your connection and retry.") }
            onDone(result)
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
        }
    }

    fun setCategoryHidden(category: NewsCategory, hidden: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setCategoryHidden(category, hidden)
            newsAnalytics.recordSignalPrefChange(
                action = if (hidden) "mute" else "unmute",
                label = category.displayName,
            )
        }
    }

    fun blockPublisher(publisherId: String) {
        viewModelScope.launch {
            preferencesRepository.setPublisherBlocked(publisherId.trim(), true)
        }
    }

    fun unblockPublisher(publisherId: String) {
        viewModelScope.launch {
            preferencesRepository.setPublisherBlocked(publisherId, false)
        }
    }

    fun setPublisherFollowed(publisherId: String, followed: Boolean, displayName: String? = null) {
        viewModelScope.launch {
            preferencesRepository.setPublisherFollowed(publisherId, followed, displayName)
        }
    }

    fun blockKeyword(keyword: String) {
        viewModelScope.launch {
            preferencesRepository.setKeywordBlocked(keyword, true)
        }
    }

    fun unblockKeyword(keyword: String) {
        viewModelScope.launch {
            preferencesRepository.setKeywordBlocked(keyword, false)
        }
    }

    fun setFavoriteTopic(topic: String, favorite: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setFavoriteTopic(topic, favorite)
        }
    }

    fun setFavoriteInterests(labels: Set<String>) {
        viewModelScope.launch {
            val expanded = InterestCard.expandFavoriteLabels(labels)
            preferencesRepository.setFavoriteTopics(expanded)
            newsAnalytics.recordSignalPrefChange(
                action = "save",
                label = "interests",
                metadata = mapOf("count" to labels.size.toString()),
            )
        }
    }

    fun setCity(city: String?) {
        viewModelScope.launch {
            preferencesRepository.setCity(city)
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferencesRepository.setLanguage(language)
        }
    }

    fun setThemeMode(themeMode: AppThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(themeMode)
        }
    }

    fun setTextSize(textSize: TextSizePreference) {
        viewModelScope.launch {
            preferencesRepository.setTextSize(textSize)
        }
    }

    fun setVideoWifiOnly(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setVideoWifiOnly(enabled)
        }
    }

    fun setRegion(region: NewsRegion) {
        viewModelScope.launch {
            preferencesRepository.setRegion(region)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setNotificationsEnabled(enabled)
            val current = preferencesRepository.preferences.first()
            FcmTopicManager.syncTopics(
                enabled = enabled,
                topics = current.notificationTopics,
            )
        }
    }

    fun setNotificationTopic(topic: String, enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setNotificationTopic(topic, enabled)
            val current = preferencesRepository.preferences.first()
            if (current.notificationsEnabled) {
                FcmTopicManager.setTopicSubscribed(topic, enabled)
            }
        }
    }
}
