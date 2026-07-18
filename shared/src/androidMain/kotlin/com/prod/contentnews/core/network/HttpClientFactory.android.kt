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
            header(HttpHeaders.UserAgent, "EyeNewz/1.0 (Android)")
            header(HttpHeaders.Accept, "image/*,*/*;q=0.8")
            if (apiKey.isNotBlank()) {
                header("X-API-Key", apiKey)
            }
        }
    }
