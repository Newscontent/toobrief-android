package com.prod.contentnews.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders

actual fun createNewsHttpClient(apiKey: String): HttpClient =
    HttpClient(Android) {
        installNewsJson()
        engine {
            connectTimeout = 30_000
            socketTimeout = 30_000
        }
        defaultRequest {
            header(HttpHeaders.CacheControl, "no-cache")
            if (apiKey.isNotBlank()) {
                header("X-API-Key", apiKey)
            }
        }
    }

actual fun createImageHttpClient(apiKey: String): HttpClient =
    HttpClient(Android) {
        engine {
            connectTimeout = 30_000
            socketTimeout = 30_000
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
    }
