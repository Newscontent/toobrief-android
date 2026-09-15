package com.prod.contentnews.util

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.network.RSS_UNDATED_PUBLISHED_AT_EPOCH_MILLIS
import com.prod.contentnews.core.network.RSS_UNDATED_TAG
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

fun Article.relativePublishedTime(): String {
    if (RSS_UNDATED_TAG in tags ||
        publishedAtEpochMillis <= RSS_UNDATED_PUBLISHED_AT_EPOCH_MILLIS
    ) {
        return "Recently"
    }
    return formatRelativeTime(publishedAtEpochMillis, kotlin.time.Clock.System.now().toEpochMilliseconds())
}

/**
 * Short install / promo link — opens Play Store via toobrief.com/get.
 * Prefer this over publisher URLs so shares drive app installs.
 */
fun buildAppShareUrl(referrerUserId: String? = null): String {
    val params = buildList {
        add("utm_source=toobrief_app")
        add("utm_medium=share")
        add("utm_campaign=get_app")
        val ref = referrerUserId?.trim().orEmpty()
        if (ref.isNotEmpty()) add("ref=$ref")
    }
    return "https://toobrief.com/get?${params.joinToString("&")}"
}

/**
 * App deep link for a story (inbound opens). Share captions use [buildAppShareUrl] instead.
 */
fun buildArticleShareUrl(
    articleId: String,
    referrerUserId: String? = null,
): String {
    val id = articleId.trim().ifBlank { "home" }
    val base = "https://toobrief.com/a/$id"
    val params = buildList {
        add("utm_source=toobrief_app")
        add("utm_medium=share")
        add("utm_campaign=story")
        add("utm_content=$id")
        val ref = referrerUserId?.trim().orEmpty()
        if (ref.isNotEmpty()) add("ref=$ref")
    }
    return "$base?${params.joinToString("&")}"
}

/** Caption: headline + short Play Store install link. No publisher URL. */
fun buildWhatsAppShareText(
    article: Article,
    referrerUserId: String? = null,
): String {
    val headline = article.headline.trim().ifBlank { "TooBrief" }
    val appLink = buildAppShareUrl(referrerUserId)
    return buildString {
        append(headline)
        append("\n\n")
        append("Stay updated on TooBrief")
        append("\n")
        append(appLink)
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

fun formatRelativeTime(epochMillis: Long, nowMillis: Long = kotlin.time.Clock.System.now().toEpochMilliseconds()): String {
    val diffMillis = (nowMillis - epochMillis).coerceAtLeast(0)
    val minutes = diffMillis / 60_000
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> if (minutes <= 5) "few minutes ago" else "$minutes minutes ago"
        minutes < 120 -> "an hour ago"
        minutes < 360 -> "few hours ago"
        minutes < 1_440 -> "${minutes / 60} hours ago"
        minutes < 2_880 -> "a day ago"
        minutes < 43_200 -> "${minutes / 1_440} days ago"
        else -> "${minutes / 43_200} mo ago"
    }
}

const val FEED_SUMMARY_WORD_TARGET = 65
const val FEED_SUMMARY_WORD_LIMIT = 65

/** Soft floor when snapping a long brief back to the previous sentence. */
internal const val FEED_SUMMARY_SENTENCE_FLOOR = 55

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

fun String.toSixtyWordSummary(): String = toSentenceAwareWordLimit(FEED_SUMMARY_WORD_LIMIT)

/**
 * Prefer the full cleaned headline. Soft-trim only for extreme lengths (share cards / legacy).
 */
fun String.toFeedHeadlineDisplay(maxChars: Int = Int.MAX_VALUE): String {
    val cleaned = sanitizeNewsText()
    if (maxChars == Int.MAX_VALUE || cleaned.length <= maxChars) return cleaned
    val truncated = cleaned.take(maxChars)
    val lastSpace = truncated.lastIndexOf(' ')
    val cut = if (lastSpace >= (maxChars * 0.55).toInt()) {
        truncated.substring(0, lastSpace)
    } else {
        truncated
    }
    return cut.trimEnd(',', ';', ':', '—', '-', ' ') + "…"
}

/**
 * Cap at [wordLimit] words, preferring a complete sentence ending in `.!?`.
 * If the source has no usable sentence boundary, keep whole words and add a full stop.
 */
fun String.toSentenceAwareWordLimit(
    wordLimit: Int = FEED_SUMMARY_WORD_LIMIT,
    sentenceFloor: Int = FEED_SUMMARY_SENTENCE_FLOOR,
): String {
    val cleaned = trim().trimEnd('…').trim()
    val words = cleaned.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return ""

    fun withTerminalPunctuation(text: String): String {
        val trimmed = text.trim().trimEnd(',', ';', ':', '—', '-', '…').trim()
        if (trimmed.isEmpty() || trimmed.last() in ".!?") return trimmed
        return "$trimmed."
    }

    fun snapToLastSentence(text: String, minWords: Int): String? {
        val end = text.indexOfLast { ch -> ch == '.' || ch == '!' || ch == '?' }
        if (end < 0) return null
        val snapped = text.substring(0, end + 1).trim()
        val count = snapped.split(Regex("\\s+")).count { it.isNotEmpty() }
        return snapped.takeIf { count >= minWords }
    }

    if (words.size <= wordLimit) {
        return withTerminalPunctuation(words.joinToString(" "))
    }

    val limited = words.take(wordLimit).joinToString(" ")
    snapToLastSentence(limited, minWords = minOf(sentenceFloor, (wordLimit * 0.4).toInt().coerceAtLeast(1)))
        ?.let { return it }

    for (n in minOf(words.size, wordLimit) downTo sentenceFloor) {
        val candidate = words.take(n).joinToString(" ")
        if (candidate.isNotEmpty() && candidate.last() in ".!?") return candidate
    }

    // Last resort: whole-word cut only (never mid-word), closed with a full stop.
    return withTerminalPunctuation(limited)
}

internal fun String.toWordLimit(wordLimit: Int): String = toSentenceAwareWordLimit(wordLimit)
