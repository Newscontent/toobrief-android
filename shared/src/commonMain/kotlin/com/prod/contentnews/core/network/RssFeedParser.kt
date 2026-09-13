package com.prod.contentnews.core.network

import com.prod.contentnews.util.FEED_SUMMARY_WORD_LIMIT
import com.prod.contentnews.util.toSentenceAwareWordLimit

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

internal const val RSS_TEASER_WORD_LIMIT = FEED_SUMMARY_WORD_LIMIT

/**
 * If the RSS description is thinner than this, prefer [content:encoded]/[content]
 * (still capped at [RSS_TEASER_WORD_LIMIT] — never store the full post).
 */
internal const val RSS_TEASER_EXPAND_BELOW_WORDS = 45

/** Drop items that still have only a one-liner after expand — keeps feed briefs near ~65. */
internal const val RSS_BRIEF_MIN_WORDS = 12

internal data class RssItem(
    val title: String,
    val link: String,
    val description: String,
    val imageUrl: String?,
    val publishedAtEpochMillis: Long?,
    val youtubeVideoId: String? = null,
)

private val itemBlockRegex = Regex("(?is)<item\\b[\\s\\S]*?</item>|<entry\\b[\\s\\S]*?</entry>")
private val enclosureRegex = Regex("""(?is)<enclosure\b[^>]*\burl=["']([^"']+)["']""")
private val mediaContentRegex = Regex("""(?is)<media:content\b[^>]*\burl=["']([^"']+)["']""")
private val mediaThumbnailRegex = Regex("""(?is)<media:thumbnail\b[^>]*\burl=["']([^"']+)["']""")
private val imgSrcRegex = Regex("""(?is)<img\b[^>]*\bsrc=["']([^"']+)["']""")
private val rawImageUrlRegex = Regex(
    """https?://[^\s"'<>]+?\.(?:jpg|jpeg|png|webp)(?:\?[^\s"'<>]*)?""",
    RegexOption.IGNORE_CASE,
)
private val cdataRegex = Regex("""(?is)<!\[CDATA\[(.*?)]]>""")
private val tagRegex = Regex("""(?is)<[^>]+>""")
private val entityRegex = Regex("""&(#x?[0-9a-fA-F]+|[a-zA-Z]+);""")
private val rfc822Regex = Regex(
    """(?i)^(?:[a-z]{3},\s*)?(\d{1,2})\s+([a-z]{3})\s+(\d{4})\s+(\d{2}):(\d{2}):(\d{2})(?:\s+(?:GMT|UTC|([+-]\d{4})))?""",
)
private val monthIndex = mapOf(
    "jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4, "may" to 5, "jun" to 6,
    "jul" to 7, "aug" to 8, "sep" to 9, "oct" to 10, "nov" to 11, "dec" to 12,
)

internal fun parseRssItems(xml: String): List<RssItem> {
    if (xml.isBlank()) return emptyList()
    return itemBlockRegex.findAll(xml).mapNotNull { match ->
        val block = match.value
        val title = innerText(block, "title")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val ytVideoId = innerText(block, "yt:videoId")?.trim()?.takeIf { it.isNotBlank() }
        val link = innerText(block, "link")
            ?: innerText(block, "guid")
            ?: attr(block, "link", "href")
            ?: ytVideoId?.let { id -> "https://www.youtube.com/watch?v=$id" }
            ?: return@mapNotNull null
        val descriptionRaw = innerText(block, "description")
            ?: innerText(block, "summary")
            ?: ""
        val encodedRaw = innerText(block, "content:encoded")
            ?: innerText(block, "content")
            ?: ""
        val image = when {
            ytVideoId != null -> "https://i.ytimg.com/vi/$ytVideoId/hqdefault.jpg"
            else -> null
        } ?: enclosureRegex.find(block)?.groupValues?.getOrNull(1)
            ?: mediaContentRegex.find(block)?.groupValues?.getOrNull(1)
            ?: mediaThumbnailRegex.find(block)?.groupValues?.getOrNull(1)
            ?: imgSrcRegex.find(block)?.groupValues?.getOrNull(1)
            ?: imgSrcRegex.find(descriptionRaw)?.groupValues?.getOrNull(1)
            ?: imgSrcRegex.find(encodedRaw)?.groupValues?.getOrNull(1)
            ?: rawImageUrlRegex.find(block)?.value
        val publishedAt = parseRssDate(
            innerText(block, "pubDate")
                ?: innerText(block, "published")
                ?: innerText(block, "updated")
                ?: innerText(block, "dc:date")
                ?: innerText(block, "dcterms:modified"),
        )
        RssItem(
            title = decodeXml(title).trim(),
            link = decodeXml(link).trim(),
            description = pickRssTeaserText(descriptionRaw, encodedRaw),
            imageUrl = normalizeImageUrl(image),
            publishedAtEpochMillis = publishedAt,
            youtubeVideoId = ytVideoId,
        )
    }.filter { item -> item.link.startsWith("http") }.toList()
}

internal fun parseRssDate(raw: String?): Long? {
    val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    runCatching {
        return Instant.parse(value).toEpochMilliseconds()
    }
    // ISO without zone → assume UTC
    if (value.length == 19 && value[10] == 'T') {
        runCatching {
            return Instant.parse("${value}Z").toEpochMilliseconds()
        }
    }
    val match = rfc822Regex.find(value.trim()) ?: return null
    val day = match.groupValues[1].toIntOrNull() ?: return null
    val month = monthIndex[match.groupValues[2].lowercase()] ?: return null
    val year = match.groupValues[3].toIntOrNull() ?: return null
    val hour = match.groupValues[4].toIntOrNull() ?: return null
    val minute = match.groupValues[5].toIntOrNull() ?: return null
    val second = match.groupValues[6].toIntOrNull() ?: return null
    val offset = match.groupValues.getOrNull(7).orEmpty()
    val local = runCatching {
        LocalDateTime(year, month, day, hour, minute, second)
    }.getOrNull() ?: return null
    val utcMillis = runCatching {
        local.toInstant(TimeZone.UTC).toEpochMilliseconds()
    }.getOrNull() ?: return null
    val offsetMinutes = parseRfc822OffsetMinutes(offset)
    return utcMillis - offsetMinutes * 60_000L
}

private fun parseRfc822OffsetMinutes(offset: String): Int {
    if (offset.isBlank() ||
        offset.equals("GMT", ignoreCase = true) ||
        offset.equals("UTC", ignoreCase = true)
    ) {
        return 0
    }
    if (offset.length != 5 || (offset[0] != '+' && offset[0] != '-')) return 0
    val sign = if (offset[0] == '-') -1 else 1
    val hours = offset.substring(1, 3).toIntOrNull() ?: return 0
    val minutes = offset.substring(3, 5).toIntOrNull() ?: return 0
    return sign * (hours * 60 + minutes)
}

/**
 * Prefer a solid ~65-word brief. Short description teasers expand from fuller RSS
 * HTML when available; always sentence-cap — never keep the full post body.
 */
internal fun pickRssTeaserText(descriptionHtml: String, fullerHtml: String): String {
    val description = stripHtml(descriptionHtml).trim()
    val fuller = stripHtml(fullerHtml).trim()
    val descWords = countRssWords(description)
    val chosen = when {
        descWords >= RSS_TEASER_EXPAND_BELOW_WORDS -> description
        fuller.isNotBlank() && countRssWords(fuller) > descWords -> fuller
        else -> description
    }
    return truncateRssTeaser(chosen)
}

internal fun truncateRssTeaser(text: String, wordLimit: Int = RSS_TEASER_WORD_LIMIT): String =
    text.toSentenceAwareWordLimit(wordLimit)

internal fun countRssWords(text: String): Int {
    val cleaned = text.trim()
    if (cleaned.isEmpty()) return 0
    return cleaned.split(Regex("\\s+")).count { it.isNotEmpty() }
}

internal fun normalizeImageUrl(raw: String?): String? {
    val url = raw?.trim()?.replace("&amp;", "&") ?: return null
    if (!url.startsWith("http")) return null
    val lowered = url.lowercase()
    if (listOf("favicon", "placeholder", "1x1", "pixel.gif").any { it in lowered }) return null
    return url
}

private fun innerText(block: String, tag: String): String? {
    val regex = Regex("(?is)<$tag\\b[^>]*>([\\s\\S]*?)</$tag>")
    val raw = regex.find(block)?.groupValues?.getOrNull(1) ?: return null
    return decodeXml(unwrapCdata(raw))
}

private fun attr(block: String, tag: String, name: String): String? {
    val regex = Regex("""(?is)<$tag\b[^>]*\b$name=["']([^"']+)["']""")
    return regex.find(block)?.groupValues?.getOrNull(1)
}

private fun unwrapCdata(value: String): String =
    cdataRegex.find(value)?.groupValues?.getOrNull(1) ?: value

private fun stripHtml(value: String): String =
    decodeXml(tagRegex.replace(unwrapCdata(value), " ")).replace(Regex("\\s+"), " ")

private fun decodeXml(value: String): String =
    entityRegex.replace(value) { match ->
        when (val body = match.groupValues[1]) {
            "amp" -> "&"
            "lt" -> "<"
            "gt" -> ">"
            "quot" -> "\""
            "apos" -> "'"
            "nbsp" -> " "
            else -> if (body.startsWith("#x") || body.startsWith("#X")) {
                body.drop(2).toIntOrNull(16)?.toChar()?.toString() ?: match.value
            } else if (body.startsWith("#")) {
                body.drop(1).toIntOrNull()?.toChar()?.toString() ?: match.value
            } else {
                match.value
            }
        }
    }
