package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.UserNewsPreferences
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess

class KtorNewsRemoteDataSource(
    private val baseUrl: String,
    private val apiKey: String = "",
    private val allowFakeFallback: Boolean = false,
    private val httpClient: io.ktor.client.HttpClient = createNewsHttpClient(apiKey),
    private val fallback: NewsRemoteDataSource = FakeNewsRemoteDataSource(),
) : NewsRemoteDataSource {
    override suspend fun fetchFeedPage(
        cursor: String?,
        preferences: UserNewsPreferences,
        deviceId: String,
        pageSize: Int,
        categories: String,
        contentType: String,
    ): FeedPageResult {
        val normalizedBase = baseUrl.trimEnd('/')
        if (normalizedBase.isBlank()) {
            val articles = if (allowFakeFallback) {
                fallback.latestArticles(preferences, deviceId)
            } else {
                emptyList()
            }
            return FeedPageResult(articles = articles, nextCursor = null)
        }
        return runCatching {
            val response = httpClient.get("$normalizedBase/v1/feed") {
                applyFeedParams(preferences, deviceId, pageSize, cursor, categories, contentType)
                header(HttpHeaders.CacheControl, "no-cache, no-store")
                header("Pragma", "no-cache")
                // Bust intermediary caches so pull-to-refresh always hits latest server data.
                parameter("_ts", kotlin.time.Clock.System.now().toEpochMilliseconds().toString())
            }
            when (response.status.value) {
                401 -> error(
                    "News server rejected the app API key (401). " +
                        "Set NEWS_API_KEY in local.properties to match the server API_KEY, " +
                        "or leave API_KEY empty on the server.",
                )
            }
            if (!response.status.isSuccess()) {
                error("Feed request failed: ${response.status}")
            }
            val body = response.body<FeedResponseDto>()
            FeedPageResult(
                articles = body.articles.map { dto -> dto.asExternalModel() },
                nextCursor = body.nextCursor,
            )
        }.getOrElse { error ->
            if (allowFakeFallback) {
                FeedPageResult(
                    articles = fallback.latestArticles(preferences, deviceId),
                    nextCursor = null,
                )
            } else {
                throw IllegalStateException(
                    "Feed request failed for $normalizedBase/v1/feed: ${error.message ?: error::class.simpleName}",
                    error,
                )
            }
        }
    }

    override suspend fun syncUserState(deviceId: String, preferences: UserNewsPreferences) {
        val normalizedBase = baseUrl.trimEnd('/')
        if (normalizedBase.isBlank() || deviceId.isBlank()) return
        runCatching {
            httpClient.post("$normalizedBase/v1/sync") {
                if (apiKey.isNotBlank()) {
                    header("X-API-Key", apiKey)
                }
                contentType(ContentType.Application.Json)
                setBody(
                    UserSyncRequestDto(
                        deviceId = deviceId,
                        favoriteTopics = preferences.favoriteTopics.toList(),
                        hiddenCategories = preferences.hiddenCategories.map { it.name },
                        blockedPublisherIds = preferences.blockedPublisherIds.toList(),
                        blockedKeywords = preferences.blockedKeywords.toList(),
                        language = preferences.language.languageTag,
                        region = preferences.region.code,
                        city = preferences.city,
                    ),
                )
            }
        }
    }

    override suspend fun searchArticles(
        query: String,
        preferences: UserNewsPreferences,
        deviceId: String,
    ): List<Article> {
        val normalizedBase = baseUrl.trimEnd('/')
        val needle = query.trim()
        if (normalizedBase.isBlank() || needle.isBlank()) {
            return emptyList()
        }
        return runCatching {
            val response = httpClient.get("$normalizedBase/v1/search") {
                if (apiKey.isNotBlank()) {
                    header("X-API-Key", apiKey)
                }
                parameter("q", needle)
                parameter("pageSize", 50)
                if (preferences.hiddenCategories.isNotEmpty()) {
                    parameter(
                        "hiddenCategories",
                        preferences.hiddenCategories.joinToString(",") { category -> category.name },
                    )
                }
                if (preferences.blockedPublisherIds.isNotEmpty()) {
                    parameter(
                        "blockedPublisherIds",
                        preferences.blockedPublisherIds.joinToString(","),
                    )
                }
                parameter("language", preferences.language.languageTag)
                parameter("region", preferences.region.code)
            }
            when (response.status.value) {
                401 -> error(
                    "News server rejected the app API key (401). " +
                        "Set NEWS_API_KEY in local.properties to match the server API_KEY, " +
                        "or leave API_KEY empty on the server.",
                )
            }
            if (!response.status.isSuccess()) {
                error("Search request failed: ${response.status}")
            }
            response.body<FeedResponseDto>().articles
                .map { dto -> dto.asExternalModel() }
        }.getOrElse { error ->
            if (allowFakeFallback) {
                fallback.searchArticles(needle, preferences, deviceId)
            } else {
                throw error
            }
        }
    }

    override suspend fun fetchArticle(articleId: String): Article? {
        val normalizedBase = baseUrl.trimEnd('/')
        val id = articleId.trim()
        if (normalizedBase.isBlank() || id.isBlank()) return null
        return runCatching {
            val response = httpClient.get("$normalizedBase/api/v1/articles/$id") {
                if (apiKey.isNotBlank()) {
                    header("X-API-Key", apiKey)
                }
            }
            if (response.status.value == 404) return null
            if (!response.status.isSuccess()) {
                error("Article request failed: ${response.status}")
            }
            response.body<BackendArticleDto>().asExternalModel()
        }.getOrElse { error ->
            if (allowFakeFallback) {
                fallback.fetchArticle(id)
            } else {
                null
            }
        }
    }

    override suspend fun fetchActivePostcards(): List<com.prod.contentnews.core.model.SharePostcard> {
        val normalizedBase = baseUrl.trimEnd('/')
        if (normalizedBase.isBlank()) return emptyList()
        return runCatching {
            val response = httpClient.get("$normalizedBase/v1/postcards/active") {
                if (apiKey.isNotBlank()) {
                    header("X-API-Key", apiKey)
                }
            }
            if (!response.status.isSuccess()) {
                return emptyList()
            }
            response.body<ActivePostcardsResponseDto>().postcards
                .map { it.asExternalModel(normalizedBase) }
        }.getOrDefault(emptyList())
    }

    private fun io.ktor.client.request.HttpRequestBuilder.applyFeedParams(
        preferences: UserNewsPreferences,
        deviceId: String,
        pageSize: Int,
        cursor: String?,
        categories: String = "",
        contentType: String = "all",
    ) {
        if (apiKey.isNotBlank()) {
            header("X-API-Key", apiKey)
        }
        parameter("pageSize", pageSize)
        if (!cursor.isNullOrBlank()) {
            parameter("cursor", cursor)
        }
        if (preferences.hiddenCategories.isNotEmpty()) {
            parameter(
                "hiddenCategories",
                preferences.hiddenCategories.joinToString(",") { category -> category.name },
            )
        }
        if (preferences.blockedPublisherIds.isNotEmpty()) {
            parameter(
                "blockedPublisherIds",
                preferences.blockedPublisherIds.joinToString(","),
            )
        }
        if (preferences.blockedKeywords.isNotEmpty()) {
            parameter(
                "blockedKeywords",
                preferences.blockedKeywords.joinToString(","),
            )
        }
        parameter("language", preferences.language.languageTag)
        parameter("region", preferences.region.code)
        if (deviceId.isNotBlank()) {
            parameter("deviceId", deviceId)
        }
        if (categories.isNotBlank()) {
            parameter("category", categories)
        } else {
            parameter("rankingVariant", "for_you")
        }
        if (contentType.isNotBlank() && contentType != "all") {
            parameter("contentType", contentType)
        }
    }
}
