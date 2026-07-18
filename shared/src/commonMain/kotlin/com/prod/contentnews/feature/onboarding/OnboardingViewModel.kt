package com.prod.contentnews.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prod.contentnews.core.domain.UserPreferencesRepository
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.FeedHub
import com.prod.contentnews.core.model.NewsRegion
import kotlinx.coroutines.launch

class OnboardingViewModel(
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {
    val preferences = preferencesRepository.preferences

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferencesRepository.setLanguage(language)
        }
    }

    fun setRegion(region: NewsRegion) {
        viewModelScope.launch {
            preferencesRepository.setRegion(region)
        }
    }

    fun completeOnboarding(selectedTopics: Set<String>) {
        viewModelScope.launch {
            val expanded = FeedHub.expandFavoriteLabels(selectedTopics)
            expanded.forEach { topic ->
                preferencesRepository.setFavoriteTopic(topic, favorite = true)
            }
            preferencesRepository.setOnboardingCompleted(completed = true)
        }
    }
}
