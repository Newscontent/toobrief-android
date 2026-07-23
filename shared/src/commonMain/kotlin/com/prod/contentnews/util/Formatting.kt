package com.prod.contentnews.util

import com.prod.contentnews.core.model.Article
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

fun Article.relativePublishedTime(): String =
    formatRelativeTime(publishedAtEpochMillis, Clock.System.now().toEpochMilliseconds())

/** WhatsApp-friendly share body: headline + short brief + link + brand. */
fun buildWhatsAppShareText(article: Article): String {
    val brief = article.feedBodyText()
        .lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString(" ")
        .ifBlank { article.summary.take(160) }
    return buildString {
        append("*")
        append(article.headline.trim())
        append("*\n\n")
        if (brief.isNotBlank()) {
            append(brief)
            append("\n\n")
        }
        append(article.originalUrl.trim())
        append("\n\n— EyeNewz · Mind Fuel for India")
    }
}

fun Article.absolutePublishedDate(): String {
    val localDate = Instant.fromEpochMilliseconds(publishedAtEpochMillis)
        .toLocalDateTime(TimeZone.currentSystemDefault())
        .date
    val month = when (localDate.monthNumber) {
        1 -> "Jan"
        2 -> "Feb"
        3 -> "Mar"
        4 -> "Apr"
        5 -> "May"
        6 -> "Jun"
        7 -> "Jul"
        8 -> "Aug"
        9 -> "Sep"
        10 -> "Oct"
        11 -> "Nov"
        else -> "Dec"
    }
    return "${localDate.dayOfMonth} $month ${localDate.year}"
}

fun formatRelativeTime(epochMillis: Long, nowMillis: Long = Clock.System.now().toEpochMilliseconds()): String {
    val diffMillis = (nowMillis - epochMillis).coerceAtLeast(0)
    val minutes = diffMillis / 60_000
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 1_440 -> "${minutes / 60} hr ago"
        minutes < 43_200 -> "${minutes / 1_440} days ago"
        else -> "${minutes / 43_200} mo ago"
    }
}

const val FEED_SUMMARY_WORD_LIMIT = 100

private val htmlTagPattern = Regex("<[^>]+>")
private val decimalEntityPattern = Regex("&#(\\d+);")
private val hexEntityPattern = Regex("&#x([0-9a-fA-F]+);", RegexOption.IGNORE_CASE)

private val namedHtmlEntities = mapOf(
    "&nbsp;" to " ",
    "&amp;" to "&",
    "&quot;" to "\"",
    "&apos;" to "'",
    "&lt;" to "<",
    "&gt;" to ">",
    "&#39;" to "'",
)

fun String.decodeHtmlEntities(): String {
    if (isEmpty()) return this

    var decoded = replace(htmlTagPattern, " ")
    decoded = decimalEntityPattern.replace(decoded) { match ->
        val codePoint = match.groupValues[1].toIntOrNull() ?: return@replace match.value
        codePoint.toUnicodeString() ?: match.value
    }
    decoded = hexEntityPattern.replace(decoded) { match ->
        val codePoint = match.groupValues[1].toIntOrNull(16) ?: return@replace match.value
        codePoint.toUnicodeString() ?: match.value
    }
    for ((entity, replacement) in namedHtmlEntities) {
        decoded = decoded.replace(entity, replacement, ignoreCase = true)
    }
    // Normalize typographic quotes/apostrophes to ASCII for stable UI/tests.
    return decoded
        .replace('\u2018', '\'')
        .replace('\u2019', '\'')
        .replace('\u201C', '"')
        .replace('\u201D', '"')
}

fun String.sanitizeNewsText(): String =
    decodeHtmlEntities()
        .replace(Regex("\\s+"), " ")
        .trim()

private fun Int.toUnicodeString(): String? =
    when {
        this < 0 -> null
        this <= 0xFFFF -> this.toChar().toString()
        this <= 0x10FFFF -> {
            val adjusted = this - 0x10000
            charArrayOf(
                (0xD800 + (adjusted ushr 10)).toChar(),
                (0xDC00 + (adjusted and 0x3FF)).toChar(),
            ).concatToString()
        }
        else -> null
    }

fun String.toSixtyWordSummary(): String {
    val words = trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.size <= FEED_SUMMARY_WORD_LIMIT) return words.joinToString(" ")
    return words.take(FEED_SUMMARY_WORD_LIMIT).joinToString(" ") + "…"
}
