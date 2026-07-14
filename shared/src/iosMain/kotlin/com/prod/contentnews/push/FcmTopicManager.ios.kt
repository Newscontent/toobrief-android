package com.prod.contentnews.push

actual object FcmTopicManager {
    actual fun sanitizeTopic(topic: String): String {
        val cleaned = topic.trim()
            .replace(Regex("[^A-Za-z0-9._~%-]+"), "_")
            .trim('.', '_', '-')
        return cleaned.ifBlank { "general" }.take(50)
    }

    actual fun setTopicSubscribed(topic: String, subscribed: Boolean) = Unit

    actual fun syncTopics(enabled: Boolean, topics: Set<String>) = Unit
}
