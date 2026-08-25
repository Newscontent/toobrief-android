package com.prod.contentnews.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prod.contentnews.core.domain.UserPreferencesRepository
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.IndiaCityCatalog
import com.prod.contentnews.core.model.IndiaStateCatalog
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
            if (region != NewsRegion.India) {
                preferencesRepository.setLanguage(AppLanguage.English)
                preferencesRepository.setState(null)
                preferencesRepository.setCity(null)
            }
        }
    }

    fun setState(state: String) {
        viewModelScope.launch {
            preferencesRepository.setState(state)
            preferencesRepository.setCity(IndiaStateCatalog.firstCity(state))
        }
    }

    fun setCity(city: String) {
        viewModelScope.launch {
            val trimmed = city.trim()
            preferencesRepository.setCity(trimmed.takeIf { it.isNotEmpty() })
            IndiaCityCatalog.stateForCity(trimmed)?.let { state ->
                preferencesRepository.setState(state)
            }
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setNotificationsEnabled(enabled)
        }
    }

    fun completeOnboarding(selectedInterestLabels: Set<String>, city: String? = null) {
        viewModelScope.launch {
            val trimmedCity = city?.trim()?.takeIf { it.isNotEmpty() }
            if (trimmedCity != null) {
                preferencesRepository.setCity(trimmedCity)
                IndiaCityCatalog.stateForCity(trimmedCity)?.let { state ->
                    preferencesRepository.setState(state)
                }
            }
            val expanded = InterestCard.expandFavoriteLabels(selectedInterestLabels)
            preferencesRepository.setFavoriteTopics(expanded)
            preferencesRepository.setOnboardingCompleted(completed = true)
        }
    }
}
