package com.prod.contentnews.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prod.contentnews.core.domain.UserPreferencesRepository
import com.prod.contentnews.core.model.LaunchCatalog
import com.prod.contentnews.core.model.NewsCategory
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {
    val preferences = preferencesRepository.preferences
    val categories = LaunchCatalog.supportedCategories

    fun setCategoryHidden(category: NewsCategory, hidden: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setCategoryHidden(category, hidden)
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

    fun setDailyDigestEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDailyDigestEnabled(enabled)
        }
    }
}
