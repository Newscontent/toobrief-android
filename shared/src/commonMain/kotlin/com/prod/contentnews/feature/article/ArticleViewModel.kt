package com.prod.contentnews.feature.article

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prod.contentnews.core.domain.EnsureArticleUseCase
import com.prod.contentnews.core.domain.MarkArticleReadUseCase
import com.prod.contentnews.core.domain.ObserveArticleUseCase
import com.prod.contentnews.core.domain.SaveArticleUseCase
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.network.NewsAnalytics
import com.prod.contentnews.core.network.NoOpNewsAnalytics
import com.prod.contentnews.platform.ArticleSpeechReader
import com.prod.contentnews.platform.NoOpArticleSpeechReader
import com.prod.contentnews.util.buildSpeakScript
import com.prod.contentnews.util.speechLanguageTag
import com.prod.contentnews.core.domain.UserPreferencesRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ArticleViewModel(
    private val articleId: String,
    observeArticle: ObserveArticleUseCase,
    private val ensureArticle: EnsureArticleUseCase,
    private val markArticleRead: MarkArticleReadUseCase,
    private val saveArticle: SaveArticleUseCase,
    private val preferencesRepository: UserPreferencesRepository,
    private val articleSpeechReader: ArticleSpeechReader = NoOpArticleSpeechReader(),
    private val newsAnalytics: NewsAnalytics = NoOpNewsAnalytics,
) : ViewModel() {
    val article = observeArticle(articleId)

    private val _isLoading = MutableStateFlow(true)
    val isLoading = _isLoading.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking = _isSpeaking.asStateFlow()

    private var speechWatchJob: Job? = null

    private var loadJob: Job? = null

    init { retryLoad() }

    fun retryLoad() {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            _isLoading.value = true
            try {
                val loaded = ensureArticle(articleId)
                if (loaded != null) markArticleRead(articleId)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Failed requests leave an accessible retry state, never a stuck spinner.
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun setSaved(articleId: String, saved: Boolean) {
        viewModelScope.launch {
            saveArticle(articleId, saved)
        }
    }

    fun toggleSpeak(article: Article) {
        if (_isSpeaking.value) {
            stopSpeaking()
            return
        }
        val script = buildSpeakScript(article)
        if (script.isBlank()) return
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            val languageTag = speechLanguageTag(article, prefs.language)
            speechWatchJob?.cancel()
            articleSpeechReader.stop()
            _isSpeaking.value = true
            articleSpeechReader.speak(script, languageTag)
            watchSpeechCompletion()
        }
    }

    fun stopSpeaking() {
        speechWatchJob?.cancel()
        speechWatchJob = null
        articleSpeechReader.stop()
        _isSpeaking.value = false
    }

    fun recordShare(articleId: String) {
        viewModelScope.launch {
            newsAnalytics.recordShare(articleId)
        }
    }

    private fun watchSpeechCompletion() {
        speechWatchJob?.cancel()
        speechWatchJob = viewModelScope.launch {
            delay(750)
            if (!articleSpeechReader.isSpeaking.value) {
                _isSpeaking.value = false
                return@launch
            }
            var sawSpeaking = articleSpeechReader.isSpeaking.value
            articleSpeechReader.isSpeaking.collect { speaking ->
                if (speaking) {
                    sawSpeaking = true
                } else if (sawSpeaking) {
                    _isSpeaking.value = false
                }
            }
        }
    }

    override fun onCleared() {
        ensureArticle.releaseProtection(articleId)
        stopSpeaking()
        super.onCleared()
    }
}
