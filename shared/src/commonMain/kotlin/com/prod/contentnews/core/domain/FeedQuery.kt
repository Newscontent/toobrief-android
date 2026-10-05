package com.prod.contentnews.core.domain

/**
 * Controls how a feed page is fetched and how local cache is updated.
 */
data class FeedQuery(
    /** Comma-separated [com.prod.contentnews.core.model.NewsCategory] names; empty = all. */
    val categories: String = "",
    /** Background prefetch must not replace the visible hub’s cursor. */
    val activateHub: Boolean = true,
    /** `all`, `video`, or `image`. Default image to match the All hub. */
    val contentType: String = "image",
    /**
     * When true, unsaved local stories are cleared (all, or only matching [categories])
     * before upserting remote. Use for pull-to-refresh / stale rebuild only.
     * Hub switches should set false so sibling hubs stay warm in Room.
     */
    val replaceLocalFeed: Boolean = true,
    /**
     * Max remote feed pages to walk while collecting unseen stories on refresh.
     * Soft hub switch: 1–2. Pull-to-refresh / cold: higher.
     */
    val maxUnseenPages: Int = 40,
    /** Skip POST /v1/sync on soft hub switches (prefs already synced). */
    val skipRemoteSync: Boolean = false,
    /**
     * Deprecated no-op for call sites: client never overlays RSS.
     * Kept so soft-hub refresh flags compile without behavior change.
     */
    val skipRssOverlay: Boolean = false,
)
