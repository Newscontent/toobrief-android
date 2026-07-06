package com.prod.contentnews.push

import android.content.Context
import com.google.firebase.messaging.FirebaseMessaging
import com.prod.contentnews.BuildConfig
import kotlinx.coroutines.tasks.await

object PushTokenRegistrar {
    suspend fun registerIfAvailable(context: Context) {
        if (!BuildConfig.ENABLE_CRASHLYTICS) {
            return
        }
        val token = runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull()
            ?: return
        DeviceRegistration.register(
            context = context,
            apiBaseUrl = BuildConfig.NEWS_API_BASE_URL,
            apiKey = BuildConfig.NEWS_API_KEY,
            fcmToken = token,
        )
    }
}
