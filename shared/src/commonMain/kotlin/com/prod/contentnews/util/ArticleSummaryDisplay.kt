package com.prod.contentnews.util

import com.prod.contentnews.core.model.Article

private val hnMetadataPattern = Regex(
    pattern = "(Article URL:|Comments URL:|Points:\\s*\\d+|#\\s*Comments:)",
    option = RegexOption.IGNORE_CASE,
)

const val BRIEF_UPDATING_COPY = "Brief updating…"

/**
 * Floor for showing a card. Keep at 42 so already-published Nova/Blink cards
 * stay visible while the server targets the newer 50–58 band for new rewrites.
 */
const val MIN_FEED_BRIEF_WORDS = 42

fun Article.isWeakSummary(): Boolean {
    if (isMetadataOnly()) return true
    val cleaned = summary.trim()
    if (cleaned.isEmpty()) return true
    if (cleaned.startsWith("Headline and link only", ignoreCase = true)) return true
    if (hnMetadataPattern.containsMatchIn(cleaned)) return true
    val words = cleaned.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return true
    val urlLike = words.count { word -> word.startsWith("http") || "://" in word }
    return urlLike >= 2 || (words.isNotEmpty() && urlLike.toFloat() / words.size > 0.2f)
}

/**
 * Brief for the card and article screen.
 * Weak/metadata teasers show a short updating state — never category filler.
 */
fun Article.feedSummaryText(): String? {
    val text = feedBodyText()
    return text.takeIf { it.isNotBlank() }
}

fun Article.feedBodyText(wordLimit: Int = FEED_SUMMARY_WORD_LIMIT): String {
    if (summaryOrigin == "editorial_withdrawn") return summary
    if (isMetadataOnly() || isWeakSummary()) {
        return BRIEF_UPDATING_COPY
    }
    if (isClearTake) {
        // Server already enforced the 42–52 word band (Blink70 / CPU / extractive / etc.).
        // Show that brief as-is — do not strip sentences or prefer a short lede.
        return summary.sanitizeNewsText()
    }
    // Prefer one complete brief. Never glue truncated RSS + fuller copy (that restarts mid-card).
    val ledeText = lede?.sanitizeNewsText().orEmpty()
    val summaryText = summary.sanitizeNewsText()
    val publisherTeaser = dedupeRepeatedBrief(pickBestBrief(ledeText, summaryText))
    return buildFeedBodyText(
        headline = headline,
        summary = publisherTeaser,
        whyItMatters = whyItMatters,
        takeaways = takeaways,
        tags = tags,
        publisherName = publisher.name,
        categoryName = category.displayName,
        wordLimit = wordLimit,
    )
}

fun Article.hasFeedReadyBrief(minWords: Int = MIN_FEED_BRIEF_WORDS): Boolean {
    if (summaryOrigin == "editorial_withdrawn") return false
    if (mediaType == "video" && (!videoUrl.isNullOrBlank() || !hostedVideoUrl.isNullOrBlank())) {
        if (!hasLaunchReadyVideo()) return false
        val body = feedBodyText()
        if (body != BRIEF_UPDATING_COPY && countWords(body) >= 6) return true
        return countWords("$headline $summary") >= 6
    }
    val text = feedBodyText()
    return text != BRIEF_UPDATING_COPY && countWords(text) >= minWords
}

/**
 * Choose a single best brief. Overlapping / truncated pairs use the longer complete text.
 */
internal fun pickBestBrief(primary: String, secondary: String): String {
    if (primary.isBlank()) return secondary
    if (secondary.isBlank()) return primary
    if (primary.equals(secondary, ignoreCase = true)) return primary

    val a = primary.trimEnd('…', '.', ' ')
    val b = secondary.trimEnd('…', '.', ' ')
    if (a.contains(b, ignoreCase = true)) return primary
    if (b.contains(a, ignoreCase = true)) return secondary

    val shared = sharedPrefixWordCount(primary, secondary)
    val minWords = minOf(countWords(primary), countWords(secondary))
    // Same story restarted (common when RSS teaser is truncated then lede repeats it).
    if (shared >= 8 || (minWords > 0 && shared.toFloat() / minWords >= 0.45f)) {
        return if (countWords(primary) >= countWords(secondary)) primary else secondary
    }

    // Truly complementary: keep the longer one only so the card stays one clear brief.
    return if (countWords(primary) >= countWords(secondary)) primary else secondary
}

/** Drop a brief that restarts mid-string (truncated RSS glued to full copy). */
internal fun dedupeRepeatedBrief(text: String): String {
    val cleaned = text.sanitizeNewsText()
    val words = cleaned.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.size < 16) return cleaned
    val probeLen = 8
    for (start in probeLen until words.size - probeLen) {
        val head = words.take(probeLen).joinToString(" ").lowercase()
        val repeat = words.drop(start).take(probeLen).joinToString(" ").lowercase()
        if (head == repeat) {
            return words.take(start).joinToString(" ").trimEnd('…', '.', ' ')
        }
    }
    return cleaned
}

private fun sharedPrefixWordCount(a: String, b: String): Int {
    val aw = a.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val bw = b.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    var i = 0
    while (i < aw.size && i < bw.size) {
        val left = aw[i].trimEnd(',', '.', '!', '?', ';', ':', '…')
        val right = bw[i].trimEnd(',', '.', '!', '?', ';', ':', '…')
        if (left != right) break
        i++
    }
    return i
}

fun buildFeedBodyText(
    headline: String,
    summary: String,
    whyItMatters: String?,
    takeaways: List<String> = emptyList(),
    tags: List<String>,
    publisherName: String,
    categoryName: String,
    wordLimit: Int = FEED_SUMMARY_WORD_LIMIT,
): String {
    val chunks = linkedSetOf<String>()

    fun addChunk(text: String?) {
        val cleaned = text?.sanitizeNewsText() ?: return
        if (cleaned.isBlank()) return
        val lower = cleaned.lowercase()
        if (chunks.any { existing ->
                val existingLower = existing.lowercase()
                existingLower == lower || existingLower in lower || lower in existingLower
            }
        ) {
            return
        }
        chunks.add(cleaned)
    }

    addChunk(removeHeadlineEcho(dedupeRepeatedBrief(summary), headline))
    addChunk(whyItMatters)
    takeaways.forEach { takeaway -> addChunk(removeHeadlineEcho(takeaway, headline)) }
    if (chunks.isEmpty()) {
        addChunk(headline)
    }
    if (chunks.isEmpty()) {
        return BRIEF_UPDATING_COPY
    }

    if (countWords(chunks.joinToString(" ")) < wordLimit && tags.isNotEmpty()) {
        addChunk("Related: ${tags.take(4).joinToString(", ")}.")
    }

    return chunks.joinToString(" ").toSentenceAwareWordLimit(wordLimit)
}

internal fun removeHeadlineEcho(text: String, headline: String): String {
    val cleaned = text.sanitizeNewsText()
    val headlineWords = normalizedWords(headline)
    if (cleaned.isBlank() || headlineWords.size < 4) return cleaned

    val sentences = cleaned
        .split(Regex("(?<=[.!?])\\s+"))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    if (sentences.size <= 1) {
        val stripped = stripHeadlinePrefix(cleaned, headlineWords)
        return preferFullBrief(cleaned, stripped)
    }

    val kept = sentences.filterNot { sentence ->
        val sentenceWords = normalizedWords(sentence)
        if (sentenceWords.isEmpty()) {
            false
        } else {
            sentenceWords == headlineWords || headlineOverlap(sentenceWords, headlineWords) >= 0.82f
        }
    }
    val stripped = kept.joinToString(" ").ifBlank { stripHeadlinePrefix(cleaned, headlineWords) }
    return preferFullBrief(cleaned, stripped)
}

/** A repeated headline must not make a thin teaser count as a complete brief. */
private fun preferFullBrief(full: String, stripped: String): String = stripped.ifBlank { full }

private fun stripHeadlinePrefix(text: String, headlineWords: List<String>): String {
    val textWords = normalizedWords(text)
    if (textWords.size <= headlineWords.size) return text
    if (textWords.take(headlineWords.size) != headlineWords) return text
    return text
        .split(Regex("\\s+"))
        .drop(headlineWords.size)
        .joinToString(" ")
        .trimStart('.', '!', '?', ':', '-', ' ', '\u2026')
        .trim()
}

private fun headlineOverlap(words: List<String>, headlineWords: List<String>): Float {
    val headlineSet = headlineWords.toSet()
    val overlap = words.count { it in headlineSet }
    return overlap.toFloat() / maxOf(words.size, headlineWords.size)
}

private fun normalizedWords(text: String): List<String> =
    text.sanitizeNewsText()
        .lowercase()
        .split(Regex("\\s+"))
        .map { word -> word.trim { ch -> !ch.isLetterOrDigit() } }
        .filter { it.isNotEmpty() }

private fun countWords(text: String): Int =
    text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }

/** The postcard shows the actual whole brief, without a second word cap or metadata padding. */
fun Article.postcardBriefText(): String =
    if (isWeakSummary()) feedBodyText() else summary.sanitizeNewsText()
