package com.prod.contentnews.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin

actual fun createNewsHttpClient(): HttpClient =
    HttpClient(Darwin) {
        installNewsJson()
        configureRequest {
            setTimeoutInterval(30.0)
        }
    }

actual fun createImageHttpClient(): HttpClient = createNewsHttpClient()
