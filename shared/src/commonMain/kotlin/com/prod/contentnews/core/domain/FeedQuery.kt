package com.prod.contentnews.core.domain

/**
 * Controls how a feed page is fetched and how local cache is updated.
 */
data class FeedQuery(
    /** Comma-separated [com.prod.contentnews.core.model.NewsCategory] names; empty = all. */
    val categories: String = "",
    /** `all`, `video`, or `image`. Default image to match the All hub. */
    val contentType: String = "image",
    /**
     * When true, unsaved local stories are cleared (all, or only matching [categories])
     * before upserting an unread-only remote queue at ranks 0..n.
     * Refresh always rebuilds an unseen queue; this flag is retained for API compatibility.
     */
    val replaceLocalFeed: Boolean = true,
)
