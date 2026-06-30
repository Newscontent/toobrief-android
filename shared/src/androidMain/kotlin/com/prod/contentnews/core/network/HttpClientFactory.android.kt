package com.prod.contentnews.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android

actual fun createNewsHttpClient(): HttpClient =
    HttpClient(Android) {
        installNewsJson()
        engine {
            connectTimeout = 30_000
            socketTimeout = 30_000
        }
    }
