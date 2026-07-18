package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.UserNewsPreferences
import kotlinx.serialization.Serializable

data class FeedPageResult(
    val articles: List<Article>,
    val nextCursor: String?,
)

interface NewsRemoteDataSource {
    suspend fun latestArticles(
        preferences: UserNewsPreferences = UserNewsPreferences(),
        deviceId: String = "anonymous",
    ): List<Article> = fetchFeedPage(null, preferences, deviceId).articles

    suspend fun fetchFeedPage(
        cursor: String?,
        preferences: UserNewsPreferences = UserNewsPreferences(),
        deviceId: String = "anonymous",
        pageSize: Int = FEED_PAGE_SIZE,
        categories: String = "",
        contentType: String = "all",
    ): FeedPageResult

    suspend fun syncUserState(
        deviceId: String,
        preferences: UserNewsPreferences,
    ) = Unit

    suspend fun searchArticles(
        query: String,
        preferences: UserNewsPreferences = UserNewsPreferences(),
        deviceId: String = "anonymous",
    ): List<Article>
}

const val FEED_PAGE_SIZE = 20

@Serializable
data class BackendArticleDto(
    val id: String,
    val headline: String,
    val summary: String,
    val originalUrl: String,
    val publisherId: String,
    val publisherName: String,
    val publisherHomeUrl: String,
    val publishedAtEpochMillis: Long,
    val category: String,
    val readingTimeMinutes: Int,
    val imageUrl: String? = null,
    val thumbnailUrl: String? = null,
    val license: ContentLicense = ContentLicense.LicensedSummary,
    val language: String = "en",
    val region: String = "global",
    val tags: List<String> = emptyList(),
    val whyItMatters: String? = null,
    val takeaways: List<String> = emptyList(),
    val quizPrompt: String? = null,
    val quizOptions: List<String> = emptyList(),
    val quizAnswerIndex: Int? = null,
    val mediaType: String = "image",
    val videoUrl: String? = null,
    val hostedVideoUrl: String? = null,
    val videoMimeType: String? = null,
    val videoDurationMs: Int? = null,
    val posterUrl: String? = null,
)

@Serializable
data class FeedResponseDto(
    val articles: List<BackendArticleDto>,
    val nextCursor: String? = null,
    val generatedAtEpochMillis: Long,
)

@Serializable
data class UserSyncRequestDto(
    val deviceId: String,
    val favoriteTopics: List<String> = emptyList(),
    val hiddenCategories: List<String> = emptyList(),
    val blockedPublisherIds: List<String> = emptyList(),
    val blockedKeywords: List<String> = emptyList(),
    val language: String = "en",
    val region: String = "global",
)

@Serializable
enum class ContentLicense {
    MetadataOnly,
    LicensedSummary,
    PublicDomain,
    PublisherApi,
}
