package com.prod.contentnews.feature.feed

/** A genuine return starts unread; the caller preserves external source/share flows. */
internal class FeedVisitPolicy(private val minimumAwayMs: Long = 1L) {
    private var backgroundAt: Long? = null
    fun background(nowMs: Long) { if (backgroundAt == null) backgroundAt = nowMs }
    fun foreground(nowMs: Long): Boolean {
        val previous = backgroundAt ?: return false
        backgroundAt = null
        return nowMs - previous >= minimumAwayMs
    }
}
