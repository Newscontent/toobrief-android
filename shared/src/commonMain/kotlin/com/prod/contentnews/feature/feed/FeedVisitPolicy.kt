package com.prod.contentnews.feature.feed

/** A genuine return starts unread; the caller preserves external source/share flows. */
internal class FeedVisitPolicy(private val minimumAwayMs: Long = 1L) {
    private var backgroundAt: Long? = null
    private var preserveReturn = false
    fun preserveNextReturn() { preserveReturn = true }
    fun background(nowMs: Long) { if (backgroundAt == null) backgroundAt = nowMs }
    fun foreground(nowMs: Long, allowFreshFeed: Boolean = true): Boolean {
        val previous = backgroundAt ?: return false
        backgroundAt = null
        val preserve = preserveReturn
        preserveReturn = false
        return allowFreshFeed && !preserve && nowMs - previous >= minimumAwayMs
    }
}
