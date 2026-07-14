package com.prod.contentnews.push

/**
 * Platform bridge for FCM topic subscribe/unsubscribe.
 * Topic labels should match Settings "notification topics" (display names).
 */
expect object FcmTopicManager {
    fun setTopicSubscribed(topic: String, subscribed: Boolean)
    fun syncTopics(enabled: Boolean, topics: Set<String>)
    fun sanitizeTopic(topic: String): String
}
