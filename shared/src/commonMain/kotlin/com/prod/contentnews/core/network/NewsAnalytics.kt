package com.prod.contentnews.core.network

import io.ktor.client.call.body
import io.ktor.client.request.get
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
    suspend fun recordLearned(articleId: String) = Unit
    suspend fun recordSkip(articleId: String, dwellMs: Long = 0) = Unit
    suspend fun recordFeedImpression(
        articleId: String,
        position: Int,
        dwellMs: Long = 0,
        rankingVariant: String = "for_you",
    ) = Unit
    suspend fun recordPushOpen(
        articleId: String = "",
        notificationId: String? = null,
        metadata: Map<String, String> = emptyMap(),
    ) = Unit
    suspend fun recordAdImpression(placement: String, metadata: Map<String, String> = emptyMap()) = Unit
    suspend fun recordAdClick(placement: String, metadata: Map<String, String> = emptyMap()) = Unit
    suspend fun recordPostcardView(postcardId: String) = Unit
    suspend fun recordPostcardShare(postcardId: String) = Unit
    suspend fun adsEnabled(): Boolean = false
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

    override suspend fun recordLearned(articleId: String) {
        postEvent("learned", articleId)
    }

    override suspend fun recordSkip(articleId: String, dwellMs: Long) {
        postEvent(
            "skip",
            articleId,
            metadata = mapOf("dwellMs" to dwellMs.coerceAtLeast(0).toString()),
        )
    }

    override suspend fun recordFeedImpression(
        articleId: String,
        position: Int,
        dwellMs: Long,
        rankingVariant: String,
    ) {
        val normalizedBase = baseUrl.trimEnd('/')
        if (normalizedBase.isBlank() || articleId.isBlank()) return
        runCatching {
            httpClient.post("$normalizedBase/api/v1/feed/impression") {
                if (apiKey.isNotBlank()) {
                    header("X-API-Key", apiKey)
                }
                contentType(ContentType.Application.Json)
                setBody(
                    AnalyticsEventPayload(
                        articleId = articleId,
                        deviceId = deviceIdProvider(),
                        metadata = mapOf(
                            "position" to position.toString(),
                            "dwellMs" to dwellMs.coerceAtLeast(0).toString(),
                            "rankingVariant" to rankingVariant,
                        ),
                    ),
                )
            }
        }
    }

    override suspend fun recordPushOpen(
        articleId: String,
        notificationId: String?,
        metadata: Map<String, String>,
    ) {
        val normalizedBase = baseUrl.trimEnd('/')
        if (normalizedBase.isBlank()) return
        val meta = metadata.toMutableMap()
        if (!notificationId.isNullOrBlank()) {
            meta["notificationId"] = notificationId
        }
        runCatching {
            httpClient.post("$normalizedBase/api/v1/events/push_open") {
                if (apiKey.isNotBlank()) {
                    header("X-API-Key", apiKey)
                }
                contentType(ContentType.Application.Json)
                setBody(
                    PushOpenPayload(
                        articleId = articleId,
                        deviceId = deviceIdProvider(),
                        notificationId = notificationId?.toIntOrNull(),
                        metadata = meta,
                    ),
                )
            }
        }
    }

    override suspend fun recordAdImpression(placement: String, metadata: Map<String, String>) {
        if (!adsEnabled()) return
        // Native ad SDK not wired yet — gate keeps impressions off until D7 retention > 20%.
        postEvent(
            "ad_impression",
            articleId = "ad:$placement",
            metadata = metadata + ("placement" to placement),
        )
    }

    override suspend fun recordAdClick(placement: String, metadata: Map<String, String>) {
        if (!adsEnabled()) return
        postEvent(
            "ad_click",
            articleId = "ad:$placement",
            metadata = metadata + ("placement" to placement),
        )
    }

    override suspend fun adsEnabled(): Boolean {
        val normalizedBase = baseUrl.trimEnd('/')
        if (normalizedBase.isBlank()) return false
        return runCatching {
            val response = httpClient.get("$normalizedBase/api/v1/ads/status") {
                if (apiKey.isNotBlank()) {
                    header("X-API-Key", apiKey)
                }
            }
            val body = response.body<AdsStatusPayload>()
            body.enabled
        }.getOrDefault(false)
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

@Serializable
private data class PushOpenPayload(
    val articleId: String = "",
    val deviceId: String = "anonymous",
    val notificationId: Int? = null,
    val metadata: Map<String, String> = emptyMap(),
)

@Serializable
private data class AdsStatusPayload(
    val enabled: Boolean = false,
    val d7Retention: Double? = null,
    val threshold: Double? = null,
)

