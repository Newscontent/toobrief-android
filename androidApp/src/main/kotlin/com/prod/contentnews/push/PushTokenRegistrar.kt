package com.prod.contentnews.push

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.google.firebase.messaging.FirebaseMessaging
import com.prod.contentnews.BuildConfig
import com.prod.contentnews.core.datastore.DataStoreUserPreferencesRepository
import com.prod.contentnews.core.model.DAILY_SPARK_FCM_TOPIC
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await

object PushTokenRegistrar {
    fun registerIfAvailable(context: Context) {
        if (!BuildConfig.ENABLE_FIREBASE) return
        val work = OneTimeWorkRequestBuilder<PushRegistrationWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            "toobrief-push-registration", ExistingWorkPolicy.KEEP, work,
        )
    }

    internal suspend fun registerNow(context: Context) {
        val messaging = FirebaseMessaging.getInstance()
        // Attempt topic enrollment independently of our API registration.
        val topicResult = runCatching {
            val prefs = DataStoreUserPreferencesRepository(context).preferences.first()
            val topics = prefs.notificationTopics.map(FcmTopicManager::sanitizeTopic).toSet() +
                setOf("breaking", DAILY_SPARK_FCM_TOPIC)
            topics.forEach { topic ->
                if (prefs.notificationsEnabled) messaging.subscribeToTopic(topic).await()
                else messaging.unsubscribeFromTopic(topic).await()
            }
        }
        topicResult.exceptionOrNull()?.let { error ->
            if (error is CancellationException) throw error
            Log.w("TooBriefFCM", "Notification topic synchronization failed", error)
        }
        val token = messaging.token.await()
        DeviceRegistration.register(
            context = context,
            apiBaseUrl = BuildConfig.NEWS_API_BASE_URL,
            apiKey = BuildConfig.NEWS_API_KEY,
            fcmToken = token,
        )
        topicResult.getOrThrow()
    }
}
