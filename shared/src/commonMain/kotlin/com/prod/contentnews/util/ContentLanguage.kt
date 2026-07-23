package com.prod.contentnews.util

import com.prod.contentnews.core.model.AppLanguage

private val spanishHintRegex = Regex(
    """\b(el|la|los|las|del|una|unos|unas|por|para|como|más|esta|este|estos|está|están|invita|comunicación|lanzamiento|telescopio|medios|acreditación|plazo|misión|noticias)\b|[áéíóúñ¿¡]""",
    RegexOption.IGNORE_CASE,
)

private val nonLatinScriptRegex = Regex(
    """[\u0900-\u097F\u0980-\u09FF\u0A00-\u0A7F\u0A80-\u0AFF\u0B00-\u0B7F\u0B80-\u0BFF\u0C00-\u0C7F\u0C80-\u0CFF\u0D00-\u0D7F\u0600-\u06FF]""",
)

private val hindiScriptRegex = Regex("""[\u0900-\u097F]""")

private val latinWordRegex = Regex("""[A-Za-zÁÉÍÓÚÑáéíóúñ]{3,}""")

/**
 * Heuristic used when the user chose English: drop Spanish/non-English bodies that
 * were incorrectly tagged as English upstream (e.g. NASA ES press releases).
 */
fun looksLikeEnglishContent(headline: String, summary: String): Boolean {
    val sample = "$headline $summary".trim()
    if (sample.isBlank()) return true
    val lowered = sample.lowercase()
    if ("read this release in english" in lowered) return false
    if (nonLatinScriptRegex.containsMatchIn(sample)) return false
    val spanishHits = spanishHintRegex.findAll(sample).count()
    val latinWords = latinWordRegex.findAll(sample).count()
    if (latinWords > 0 && spanishHits >= 3 && spanishHits >= maxOf(2, latinWords / 4)) {
        return false
    }
    return true
}

/** True when headline/summary contain Devanagari (Hindi) script. */
fun looksLikeHindiContent(headline: String, summary: String): Boolean {
    val sample = "$headline $summary".trim()
    if (sample.isBlank()) return false
    return hindiScriptRegex.containsMatchIn(sample)
}

fun AppLanguage.requiresEnglishBody(): Boolean = this == AppLanguage.English
