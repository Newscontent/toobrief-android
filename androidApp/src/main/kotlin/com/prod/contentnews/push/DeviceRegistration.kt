package com.prod.contentnews.push

import android.content.Context
import com.prod.contentnews.core.device.DeviceIdProvider
import com.prod.contentnews.core.network.createNewsHttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

object DeviceRegistration {
    suspend fun register(
        context: Context,
        apiBaseUrl: String,
        apiKey: String,
        fcmToken: String,
    ) {
        val normalizedBase = apiBaseUrl.trimEnd('/')
        check(normalizedBase.isNotBlank()) { "Notification API URL is missing" }
        check(fcmToken.isNotBlank()) { "Firebase returned an empty registration token" }
        val deviceId = DeviceIdProvider(context).deviceId()
        val payload =
            """{"deviceId":"$deviceId","fcmToken":"${fcmToken.replace("\"", "\\\"")}","platform":"android"}"""
        val client = createNewsHttpClient(apiKey)
        try {
            val response = client.post("$normalizedBase/api/v1/devices/register") {
                if (apiKey.isNotBlank()) {
                    header("X-API-Key", apiKey)
                }
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            check(response.status.value in 200..299) {
                "Device registration failed with HTTP ${response.status.value}"
            }
        } finally {
            client.close()
        }
    }
}
