package com.prod.contentnews.feature.saved

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prod.contentnews.core.domain.ObserveSavedArticlesUseCase
import com.prod.contentnews.core.domain.SaveArticleUseCase
import kotlinx.coroutines.launch

class SavedViewModel(
    observeSavedArticles: ObserveSavedArticlesUseCase,
    private val saveArticle: SaveArticleUseCase,
) : ViewModel() {
    val savedArticles = observeSavedArticles()

    fun removeSaved(articleId: String) {
        viewModelScope.launch {
            saveArticle(articleId, false)
        }
    }
}
