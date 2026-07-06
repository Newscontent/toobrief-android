package com.prod.contentnews.push

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.prod.contentnews.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ContentNewsMessagingService : FirebaseMessagingService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        serviceScope.launch {
            runCatching {
                DeviceRegistration.register(
                    context = applicationContext,
                    apiBaseUrl = BuildConfig.NEWS_API_BASE_URL,
                    apiKey = BuildConfig.NEWS_API_KEY,
                    fcmToken = token,
                )
            }.onFailure { error ->
                Log.w(TAG, "Failed to register refreshed FCM token", error)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        Log.d(TAG, "Push received from=${message.from} data=${message.data}")
    }

    private companion object {
        const val TAG = "ContentNewsFCM"
    }
}
