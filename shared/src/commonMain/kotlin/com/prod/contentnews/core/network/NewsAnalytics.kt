package com.prod.contentnews.core.network

import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.Serializable

@Serializable
data class AnalyticsEventPayload(
    val articleId: String,
    val deviceId: String,
    val metadata: Map<String, String> = emptyMap(),
)

interface NewsAnalytics {
    suspend fun recordView(articleId: String, durationMs: Long = 0) = Unit
    suspend fun recordShare(articleId: String) = Unit
    suspend fun recordBookmark(articleId: String, saved: Boolean) = Unit
    suspend fun recordAdImpression(placement: String, metadata: Map<String, String> = emptyMap()) = Unit
    suspend fun recordAdClick(placement: String, metadata: Map<String, String> = emptyMap()) = Unit
}

object NoOpNewsAnalytics : NewsAnalytics

class KtorNewsAnalytics(
    private val baseUrl: String,
    private val apiKey: String = "",
    private val deviceIdProvider: suspend () -> String = { "anonymous" },
    private val httpClient: io.ktor.client.HttpClient = createNewsHttpClient(apiKey),
) : NewsAnalytics {
    override suspend fun recordView(articleId: String, durationMs: Long) {
        postEvent(
            "view",
            articleId,
            metadata = if (durationMs > 0) mapOf("durationMs" to durationMs.toString()) else emptyMap(),
        )
    }

    override suspend fun recordShare(articleId: String) {
        postEvent("share", articleId)
    }

    override suspend fun recordBookmark(articleId: String, saved: Boolean) {
        if (saved) {
            postEvent("bookmark", articleId)
        }
    }

    override suspend fun recordAdImpression(placement: String, metadata: Map<String, String>) {
        postEvent(
            eventType = "ad_impression",
            articleId = "ad:$placement",
            metadata = metadata + mapOf("placement" to placement),
        )
    }

    override suspend fun recordAdClick(placement: String, metadata: Map<String, String>) {
        postEvent(
            eventType = "ad_click",
            articleId = "ad:$placement",
            metadata = metadata + mapOf("placement" to placement),
        )
    }

    private suspend fun postEvent(
        eventType: String,
        articleId: String,
        metadata: Map<String, String> = emptyMap(),
    ) {
        val normalizedBase = baseUrl.trimEnd('/')
        if (normalizedBase.isBlank() || articleId.isBlank()) {
            return
        }
        runCatching {
            httpClient.post("$normalizedBase/api/v1/events/$eventType") {
                if (apiKey.isNotBlank()) {
                    header("X-API-Key", apiKey)
                }
                contentType(ContentType.Application.Json)
                setBody(
                    AnalyticsEventPayload(
                        articleId = articleId,
                        deviceId = deviceIdProvider(),
                        metadata = metadata,
                    ),
                )
            }
        }
    }
}
