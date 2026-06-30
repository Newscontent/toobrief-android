package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory
import kotlinx.serialization.Serializable

interface NewsRemoteDataSource {
    suspend fun latestArticles(): List<Article>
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
    val category: NewsCategory,
    val readingTimeMinutes: Int,
    val imageUrl: String? = null,
    val license: ContentLicense = ContentLicense.LicensedSummary,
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
