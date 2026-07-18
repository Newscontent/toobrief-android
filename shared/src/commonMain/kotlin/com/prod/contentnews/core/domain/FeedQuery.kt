package com.prod.contentnews.core.domain

/**
 * Controls how a feed page is fetched and how local cache is updated.
 */
data class FeedQuery(
    /** Comma-separated [com.prod.contentnews.core.model.NewsCategory] names; empty = all. */
    val categories: String = "",
    /** `all`, `video`, or `image`. */
    val contentType: String = "all",
    /**
     * When true, unsaved local stories are cleared (all, or only matching [categories])
     * before upserting the remote page — used for pull-to-refresh.
     */
    val replaceLocalFeed: Boolean = false,
)
