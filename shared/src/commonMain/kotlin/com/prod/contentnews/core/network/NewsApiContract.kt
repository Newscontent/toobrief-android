package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.Article
import kotlinx.serialization.Serializable

import com.prod.contentnews.core.model.UserNewsPreferences

interface NewsRemoteDataSource {
    suspend fun latestArticles(
        preferences: UserNewsPreferences = UserNewsPreferences(),
        deviceId: String = "anonymous",
    ): List<Article>

    suspend fun searchArticles(
        query: String,
        preferences: UserNewsPreferences = UserNewsPreferences(),
        deviceId: String = "anonymous",
    ): List<Article>
}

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
    val license: ContentLicense = ContentLicense.LicensedSummary,
    val language: String = "en",
    val region: String = "global",
)

@Serializable
data class FeedResponseDto(
    val articles: List<BackendArticleDto>,
    val nextCursor: String? = null,
    val generatedAtEpochMillis: Long,
)

@Serializable
enum class ContentLicense {
    MetadataOnly,
    LicensedSummary,
    PublicDomain,
    PublisherApi,
}
