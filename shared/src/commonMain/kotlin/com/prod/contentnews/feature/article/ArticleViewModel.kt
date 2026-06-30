package com.prod.contentnews.feature.article

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prod.contentnews.core.domain.MarkArticleReadUseCase
import com.prod.contentnews.core.domain.ObserveArticleUseCase
import com.prod.contentnews.core.domain.SaveArticleUseCase
import kotlinx.coroutines.launch

class ArticleViewModel(
    articleId: String,
    observeArticle: ObserveArticleUseCase,
    private val markArticleRead: MarkArticleReadUseCase,
    private val saveArticle: SaveArticleUseCase,
) : ViewModel() {
    val article = observeArticle(articleId)

    init {
        viewModelScope.launch {
            markArticleRead(articleId)
        }
    }

    fun setSaved(articleId: String, saved: Boolean) {
        viewModelScope.launch {
            saveArticle(articleId, saved)
        }
    }
}
