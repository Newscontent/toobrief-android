package com.prod.contentnews.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpSend
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.plugin
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod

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
        install(HttpRequestRetry) {
            maxRetries = 1
            retryIf { request, response -> request.method == HttpMethod.Get && response.status.value in 502..504 }
            retryOnExceptionIf { request, cause -> request.method == HttpMethod.Get && cause is java.io.IOException }
            delayMillis { 300L }
        }
        install(HttpTimeout) { requestTimeoutMillis = 20_000 }
        engine {
            connectTimeout = 10_000
            socketTimeout = 15_000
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
