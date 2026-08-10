package com.prod.contentnews.push

object PushIntents {
    const val EXTRA_ARTICLE_ID = "articleId"
    const val EXTRA_NOTIFICATION_ID = "notificationId"
    const val EXTRA_TRAY_ID = "trayId"
    const val ACTION_OPEN_ARTICLE = "com.prod.contentnews.OPEN_ARTICLE"
    const val ACTION_BOOKMARK_ARTICLE = "com.prod.contentnews.BOOKMARK_ARTICLE"
    const val CHANNEL_ID = "breaking_news"
    const val CHANNEL_NAME = "Breaking news"

    /** Match backend TOI_TITLE_LIMIT — short punchy title. */
    const val DISPLAY_TITLE_LIMIT = 42

    /** Match backend TOI_BODY_LIMIT — one readable subtitle line. */
    const val DISPLAY_BODY_LIMIT = 110
}
