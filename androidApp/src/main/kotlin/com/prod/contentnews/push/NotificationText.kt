package com.prod.contentnews.push

/** Collapse whitespace but never cut the news headline. */
internal fun notificationHeadline(text: String): String =
    text.trim().replace(Regex("\\s+"), " ")

/** Word-boundary clip so tray text never ends mid-word with "…". */
internal fun clipAtWordBoundary(text: String, limit: Int): String {
    val cleaned = notificationHeadline(text)
    if (cleaned.length <= limit) return cleaned
    if (limit <= 1) return "…"
    val budget = limit - 1
    var window = cleaned.take(budget)
    val cut = window.lastIndexOf(' ')
    if (cut >= maxOf(8, budget / 3)) {
        window = window.take(cut)
    } else {
        window = window.trimEnd('.', ',', ';', ':', '!', '?', '-', '–', '—')
    }
    return window.trimEnd() + "…"
}
