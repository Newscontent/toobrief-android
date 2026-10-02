package com.prod.contentnews.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpSend
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.plugin
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders

private fun applyPublisherImageReferer(request: io.ktor.client.request.HttpRequestBuilder) {
    val host = request.url.host.lowercase()
    val referer = when {
        "ndtvimg.com" in host || host.endsWith("ndtv.com") -> "https://www.ndtv.com/"
        "thgim.com" in host || "thehindu.com" in host -> "https://www.thehindu.com/"
        "indianexpress.com" in host -> "https://indianexpress.com/"
        "news18.com" in host -> "https://www.news18.com/"
        else -> null
    } ?: return
    request.headers.remove(HttpHeaders.Referrer)
    request.header(HttpHeaders.Referrer, referer)
}

actual fun createNewsHttpClient(apiKey: String): HttpClient =
    HttpClient(Android) {
        installNewsJson()
        engine {
            // Production /v1/feed cold builds can exceed 30–60s; 12s caused silent
            // fake-fallback and a 2–5 card "stuck" feed on emulator/debug.
            connectTimeout = 20_000
            socketTimeout = 90_000
        }
        defaultRequest {
            if (apiKey.isNotBlank()) {
                header("X-API-Key", apiKey)
            }
        }
    }

actual fun createImageHttpClient(apiKey: String): HttpClient =
    HttpClient(Android) {
        engine {
            connectTimeout = 12_000
            socketTimeout = 12_000
        }
        defaultRequest {
            // Browser-like UA so publisher CDNs (e.g. images.indianexpress.com) are not blocked.
            header(
                HttpHeaders.UserAgent,
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36",
            )
            header(HttpHeaders.Accept, "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
            header(HttpHeaders.AcceptLanguage, "en-US,en;q=0.9")
            if (apiKey.isNotBlank()) {
                header("X-API-Key", apiKey)
            }
        }
    }.apply {
        plugin(HttpSend).intercept { request ->
            applyPublisherImageReferer(request)
            execute(request)
        }
    }
