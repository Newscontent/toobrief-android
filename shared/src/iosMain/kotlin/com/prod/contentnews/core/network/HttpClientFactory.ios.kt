package com.prod.contentnews.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header

actual fun createNewsHttpClient(apiKey: String): HttpClient =
    HttpClient(Darwin) {
        installNewsJson()
        configureRequest {
            setTimeoutInterval(30.0)
        }
        if (apiKey.isNotBlank()) {
            defaultRequest {
                header("X-API-Key", apiKey)
            }
        }
    }

actual fun createImageHttpClient(apiKey: String): HttpClient = createNewsHttpClient(apiKey)
