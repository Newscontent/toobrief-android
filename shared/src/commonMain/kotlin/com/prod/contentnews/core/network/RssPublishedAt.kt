package com.prod.contentnews.core.network

/**
 * RSS items without a reliable pubDate must not look "just now" on every fetch.
 * Tag + sentinel publishedAt keep ranking/UI honest.
 */
internal const val RSS_UNDATED_TAG = "rss_undated"

/** Stable sentinel so relative time + heat treat undated items as non-fresh. */
internal const val RSS_UNDATED_PUBLISHED_AT_EPOCH_MILLIS = 1L

/** @return publishedAtMillis to hasReliableDate */
internal fun resolveRssPublishedAt(publishedAtEpochMillis: Long?): Pair<Long, Boolean> {
    val dated = publishedAtEpochMillis?.takeIf { it > 0L }
    return if (dated != null) {
        dated to true
    } else {
        RSS_UNDATED_PUBLISHED_AT_EPOCH_MILLIS to false
    }
}
