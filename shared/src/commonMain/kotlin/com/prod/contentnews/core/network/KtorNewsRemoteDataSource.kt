package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.UserNewsPreferences
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.isSuccess

class KtorNewsRemoteDataSource(
    private val baseUrl: String,
    private val apiKey: String = "",
    private val allowFakeFallback: Boolean = false,
    private val httpClient: io.ktor.client.HttpClient = createNewsHttpClient(apiKey),
    private val fallback: NewsRemoteDataSource = FakeNewsRemoteDataSource(),
) : NewsRemoteDataSource {
    override suspend fun latestArticles(
        preferences: UserNewsPreferences,
        deviceId: String,
    ): List<Article> {
        val normalizedBase = baseUrl.trimEnd('/')
        if (normalizedBase.isBlank()) {
            return if (allowFakeFallback) fallback.latestArticles(preferences) else emptyList()
        }
        return runCatching {
            val response = httpClient.get("$normalizedBase/v1/feed") {
                if (apiKey.isNotBlank()) {
                    header("X-API-Key", apiKey)
                }
                parameter("pageSize", 100)
                parameter("refreshAt", kotlin.time.Clock.System.now().toEpochMilliseconds())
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
                if (deviceId.isNotBlank()) {
                    parameter("deviceId", deviceId)
                }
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
            response.body<FeedResponseDto>().articles
                .map { dto -> dto.asExternalModel() }
        }.getOrElse { error ->
            if (allowFakeFallback) {
                fallback.latestArticles(preferences, deviceId)
            } else {
                throw error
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
                parameter("region", preferences.region)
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
}
