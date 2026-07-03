package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.NewsCategory

interface MobileNewsApi {
    suspend fun getFeed(request: FeedRequest): FeedResponse
    suspend fun search(request: SearchRequest): FeedResponse
    suspend fun syncUserState(request: UserStateSyncRequest): UserStateSyncResponse
}

data class FeedRequest(
    val cursor: String?,
    val pageSize: Int,
    val hiddenCategories: Set<NewsCategory>,
    val blockedPublisherIds: Set<String>,
    val blockedKeywords: Set<String>,
    val language: String,
    val region: String,
)

data class SearchRequest(
    val query: String,
    val cursor: String?,
    val pageSize: Int,
    val hiddenCategories: Set<NewsCategory>,
    val blockedPublisherIds: Set<String>,
    val language: String,
    val region: String,
)

data class FeedResponse(
    val articles: List<BackendArticleDto>,
    val nextCursor: String?,
    val generatedAtEpochMillis: Long,
)

data class UserStateSyncRequest(
    val savedArticleIds: Set<String>,
    val readArticleIds: Set<String>,
    val hiddenCategories: Set<NewsCategory>,
    val blockedPublisherIds: Set<String>,
    val blockedKeywords: Set<String>,
    val favoriteTopics: Set<String>,
    val language: String,
    val region: String,
    val themeMode: String,
    val textSize: String,
)

data class UserStateSyncResponse(
    val accepted: Boolean,
    val serverTimeEpochMillis: Long,
)
