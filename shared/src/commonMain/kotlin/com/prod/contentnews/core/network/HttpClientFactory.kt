package com.prod.contentnews.core.network

import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

internal fun io.ktor.client.HttpClientConfig<*>.installNewsJson() {
    install(ContentNegotiation) {
        json(
            Json {
                ignoreUnknownKeys = true
                isLenient = true
                encodeDefaults = true
            },
        )
    }
}

expect fun createNewsHttpClient(apiKey: String = ""): HttpClient

expect fun createImageHttpClient(apiKey: String = ""): HttpClient
