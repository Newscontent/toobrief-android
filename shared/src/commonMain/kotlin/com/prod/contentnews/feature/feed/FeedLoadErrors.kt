package com.prod.contentnews.feature.feed

internal fun formatFeedLoadError(detail: String): String = when {
    detail.contains("Room cannot", ignoreCase = true) ||
        detail.contains("identity hash", ignoreCase = true) ->
        "Local news cache is out of date. Reinstall the app or clear its storage, then pull down to reload."
    detail.contains("401", ignoreCase = true) ||
        detail.contains("403", ignoreCase = true) ||
        detail.contains("API key", ignoreCase = true) ->
        "This app version can't reach the news server. Update the app or contact support."
    detail.contains("Cleartext", ignoreCase = true) ||
        detail.contains("CLEARTEXT", ignoreCase = true) ->
        "Can't load news over an insecure connection. Check your network and try again."
    detail.isNotBlank() ->
        "Can't reach the news server. Check your connection and pull down to retry."
    else ->
        "Can't reach the news server. Check your connection and pull down to retry."
}

internal fun formatFeedRefreshMessage(failureDetail: String): String = when {
    failureDetail.contains("401", ignoreCase = true) ||
        failureDetail.contains("403", ignoreCase = true) ||
        failureDetail.contains("API key", ignoreCase = true) ->
        "Couldn't refresh — this app version may need an update. Showing cached stories."
    else ->
        "Couldn't reach the news server. Showing cached stories — pull down to retry."
}
