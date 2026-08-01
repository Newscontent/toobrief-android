package com.prod.contentnews.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prod.contentnews.core.domain.UserPreferencesRepository
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.InterestCard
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

    fun setCity(city: String?) {
        viewModelScope.launch {
            preferencesRepository.setCity(city)
        }
    }

    fun completeOnboarding(selectedInterestLabels: Set<String>, city: String? = null) {
        viewModelScope.launch {
            preferencesRepository.setCity(city)
            val expanded = InterestCard.expandFavoriteLabels(selectedInterestLabels)
            preferencesRepository.setFavoriteTopics(expanded)
            preferencesRepository.setOnboardingCompleted(completed = true)
        }
    }
}
