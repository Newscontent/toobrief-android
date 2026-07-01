package com.prod.contentnews.core.domain

data class FeedRefreshResult(
    val newArticleCount: Int,
    val totalSynced: Int,
)
