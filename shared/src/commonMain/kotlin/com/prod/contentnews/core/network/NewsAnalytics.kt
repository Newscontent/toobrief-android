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

@Serializable
data class PostcardEventPayload(
    val postcardId: String,
    val action: String,
    val deviceId: String,
)

interface NewsAnalytics {
    suspend fun recordView(articleId: String, durationMs: Long = 0) = Unit
    suspend fun recordShare(articleId: String) = Unit
    suspend fun recordBookmark(articleId: String, saved: Boolean) = Unit
    suspend fun recordAdImpression(placement: String, metadata: Map<String, String> = emptyMap()) = Unit
    suspend fun recordAdClick(placement: String, metadata: Map<String, String> = emptyMap()) = Unit
    suspend fun recordPostcardView(postcardId: String) = Unit
    suspend fun recordPostcardShare(postcardId: String) = Unit
    suspend fun recordNotifOpen(articleId: String = "", metadata: Map<String, String> = emptyMap()) = Unit
    suspend fun recordRitualComplete(metadata: Map<String, String> = emptyMap()) = Unit
    suspend fun recordHubSwitch(hub: String) = Unit
    suspend fun recordDiscoverSectionTap(section: String) = Unit
    suspend fun recordSessionStart(metadata: Map<String, String> = emptyMap()) = Unit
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
        // Server has no /events/ad_* routes yet — keep client hook, do not POST into the void.
    }

    override suspend fun recordAdClick(placement: String, metadata: Map<String, String>) {
        // Server has no /events/ad_* routes yet — keep client hook, do not POST into the void.
    }

    override suspend fun recordPostcardView(postcardId: String) {
        postPostcardEvent(postcardId, "view")
    }

    override suspend fun recordPostcardShare(postcardId: String) {
        postPostcardEvent(postcardId, "share")
    }

    override suspend fun recordNotifOpen(articleId: String, metadata: Map<String, String>) {
        postEvent("notif_open", articleId.ifBlank { "system" }, metadata)
    }

    override suspend fun recordRitualComplete(metadata: Map<String, String>) {
        postEvent("ritual_complete", "system", metadata)
    }

    override suspend fun recordHubSwitch(hub: String) {
        if (hub.isBlank()) return
        postEvent("hub_switch", "system", mapOf("hub" to hub))
    }

    override suspend fun recordDiscoverSectionTap(section: String) {
        if (section.isBlank()) return
        postEvent("discover_section_tap", "system", mapOf("section" to section))
    }

    override suspend fun recordSessionStart(metadata: Map<String, String>) {
        postEvent("session_start", "system", metadata)
    }

    private suspend fun postPostcardEvent(postcardId: String, action: String) {
        val normalizedBase = baseUrl.trimEnd('/')
        if (normalizedBase.isBlank() || postcardId.isBlank()) return
        runCatching {
            httpClient.post("$normalizedBase/api/v1/events/postcard") {
                if (apiKey.isNotBlank()) {
                    header("X-API-Key", apiKey)
                }
                contentType(ContentType.Application.Json)
                setBody(
                    PostcardEventPayload(
                        postcardId = postcardId,
                        action = action,
                        deviceId = deviceIdProvider(),
                    ),
                )
            }
        }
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

