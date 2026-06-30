package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.Article
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.isSuccess

class KtorNewsRemoteDataSource(
    private val baseUrl: String,
    private val httpClient: io.ktor.client.HttpClient = createNewsHttpClient(),
    private val fallback: NewsRemoteDataSource = FakeNewsRemoteDataSource(),
) : NewsRemoteDataSource {
    override suspend fun latestArticles(): List<Article> {
        val normalizedBase = baseUrl.trimEnd('/')
        if (normalizedBase.isBlank()) {
            return fallback.latestArticles()
        }
        return runCatching {
            val response = httpClient.get("$normalizedBase/v1/feed") {
                parameter("pageSize", 50)
            }
            if (!response.status.isSuccess()) {
                error("Feed request failed: ${response.status}")
            }
            response.body<FeedResponseDto>().articles.map { dto -> dto.asExternalModel() }
        }.getOrElse {
            fallback.latestArticles()
        }
    }
}
