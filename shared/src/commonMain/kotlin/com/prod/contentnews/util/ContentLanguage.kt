package com.prod.contentnews.util

import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.Article

private val spanishHintRegex = Regex(
    """\b(el|la|los|las|del|una|unos|unas|por|para|como|más|esta|este|estos|está|están|invita|comunicación|lanzamiento|telescopio|medios|acreditación|plazo|misión|noticias)\b|[áéíóúñ¿¡]""",
    RegexOption.IGNORE_CASE,
)

private val nonLatinScriptRegex = Regex(
    """[\u0900-\u097F\u0980-\u09FF\u0A00-\u0A7F\u0A80-\u0AFF\u0B00-\u0B7F\u0B80-\u0BFF\u0C00-\u0C7F\u0C80-\u0CFF\u0D00-\u0D7F\u0600-\u06FF]""",
)

private val hindiScriptRegex = Regex("""[\u0900-\u097F]""")
private val bengaliScriptRegex = Regex("""[\u0980-\u09FF]""")
private val punjabiScriptRegex = Regex("""[\u0A00-\u0A7F]""")
private val gujaratiScriptRegex = Regex("""[\u0A80-\u0AFF]""")
private val odiaScriptRegex = Regex("""[\u0B00-\u0B7F]""")
private val tamilScriptRegex = Regex("""[\u0B80-\u0BFF]""")
private val teluguScriptRegex = Regex("""[\u0C00-\u0C7F]""")
private val kannadaScriptRegex = Regex("""[\u0C80-\u0CFF]""")
private val malayalamScriptRegex = Regex("""[\u0D00-\u0D7F]""")
private val urduScriptRegex = Regex("""[\u0600-\u06FF]""")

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

fun looksLikeTeluguContent(headline: String, summary: String): Boolean =
    teluguScriptRegex.containsMatchIn("$headline $summary")

fun looksLikeMalayalamContent(headline: String, summary: String): Boolean =
    malayalamScriptRegex.containsMatchIn("$headline $summary")

fun looksLikeTamilContent(headline: String, summary: String): Boolean =
    tamilScriptRegex.containsMatchIn("$headline $summary")

fun looksLikeKannadaContent(headline: String, summary: String): Boolean =
    kannadaScriptRegex.containsMatchIn("$headline $summary")

fun looksLikeBengaliContent(headline: String, summary: String): Boolean =
    bengaliScriptRegex.containsMatchIn("$headline $summary")

fun looksLikeGujaratiContent(headline: String, summary: String): Boolean =
    gujaratiScriptRegex.containsMatchIn("$headline $summary")

fun looksLikePunjabiContent(headline: String, summary: String): Boolean =
    punjabiScriptRegex.containsMatchIn("$headline $summary")

fun looksLikeOdiaContent(headline: String, summary: String): Boolean =
    odiaScriptRegex.containsMatchIn("$headline $summary")

fun looksLikeAssameseContent(headline: String, summary: String): Boolean =
    bengaliScriptRegex.containsMatchIn("$headline $summary")

fun looksLikeUrduContent(headline: String, summary: String): Boolean =
    urduScriptRegex.containsMatchIn("$headline $summary")

/**
 * Whether an article belongs in the user's language feed.
 *
 * Prefer the API `contentLanguage` tag (backend already filtered by `language=`).
 * Script heuristics are a fallback for blank/mis-tagged rows so Indic hubs stay filled
 * without requiring Devanagari/Telugu glyphs on every transliterated brief.
 */
fun Article.matchesPreferredLanguage(language: AppLanguage): Boolean {
    val tag = contentLanguage.trim().lowercase()
    val preferred = language.languageTag.lowercase()
    if (tag.isNotBlank()) {
        val tagBase = tag.substringBefore('-')
        return when (language) {
            AppLanguage.English -> {
                if (tagBase == "en") {
                    looksLikeEnglishContent(headline, summary)
                } else {
                    // Mis-tagged Latin row: keep only if it still reads as English.
                    looksLikeEnglishContent(headline, summary)
                }
            }
            else -> {
                when {
                    tagBase == preferred || tag.startsWith("$preferred-") -> true
                    // Mis-tagged English that is actually in the preferred script.
                    tagBase == "en" -> hasPreferredScript(language)
                    // Different language tag — never leak into this session.
                    else -> false
                }
            }
        }
    }
    return when (language) {
        AppLanguage.English -> looksLikeEnglishContent(headline, summary)
        else -> hasPreferredScript(language)
    }
}

fun Article.hasPreferredScript(language: AppLanguage): Boolean =
    when (language) {
        AppLanguage.English -> looksLikeEnglishContent(headline, summary)
        AppLanguage.Hindi, AppLanguage.Marathi -> looksLikeHindiContent(headline, summary)
        AppLanguage.Telugu -> looksLikeTeluguContent(headline, summary)
        AppLanguage.Malayalam -> looksLikeMalayalamContent(headline, summary)
        AppLanguage.Tamil -> looksLikeTamilContent(headline, summary)
        AppLanguage.Kannada -> looksLikeKannadaContent(headline, summary)
        AppLanguage.Bengali -> looksLikeBengaliContent(headline, summary)
        AppLanguage.Gujarati -> looksLikeGujaratiContent(headline, summary)
        AppLanguage.Punjabi -> looksLikePunjabiContent(headline, summary)
        AppLanguage.Odia -> looksLikeOdiaContent(headline, summary)
        AppLanguage.Assamese -> looksLikeAssameseContent(headline, summary)
        AppLanguage.Urdu -> looksLikeUrduContent(headline, summary)
    }

fun AppLanguage.requiresEnglishBody(): Boolean = this == AppLanguage.English
