package com.prod.contentnews.push

import com.google.firebase.messaging.FirebaseMessaging

actual object FcmTopicManager {
    actual fun sanitizeTopic(topic: String): String {
        val cleaned = topic.trim()
            .replace(Regex("[^A-Za-z0-9._~%-]+"), "_")
            .trim('.', '_', '-')
        return cleaned.ifBlank { "general" }.take(50)
    }

    actual fun setTopicSubscribed(topic: String, subscribed: Boolean) {
        val safe = sanitizeTopic(topic)
        runCatching {
            val messaging = FirebaseMessaging.getInstance()
            if (subscribed) {
                messaging.subscribeToTopic(safe)
            } else {
                messaging.unsubscribeFromTopic(safe)
            }
        }
    }

    actual fun syncTopics(enabled: Boolean, topics: Set<String>) {
        runCatching {
            val messaging = FirebaseMessaging.getInstance()
            if (enabled) {
                messaging.subscribeToTopic("breaking")
                messaging.subscribeToTopic(com.prod.contentnews.core.model.DAILY_SPARK_FCM_TOPIC)
                topics.forEach { topic -> messaging.subscribeToTopic(sanitizeTopic(topic)) }
            } else {
                messaging.unsubscribeFromTopic("breaking")
                messaging.unsubscribeFromTopic(com.prod.contentnews.core.model.DAILY_SPARK_FCM_TOPIC)
                topics.forEach { topic -> messaging.unsubscribeFromTopic(sanitizeTopic(topic)) }
            }
        }
    }
}
