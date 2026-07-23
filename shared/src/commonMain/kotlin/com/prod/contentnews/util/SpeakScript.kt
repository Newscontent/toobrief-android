package com.prod.contentnews.util

import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.Article

private val urlRegex = Regex("""https?://\S+|www\.\S+""", RegexOption.IGNORE_CASE)
private val bracketTagRegex = Regex("""\[[^\]]+]""")
private val multiSpaceRegex = Regex("""\s+""")

/**
 * Builds a spoken news brief: headline, summary, then up to 3 takeaways / why-it-matters.
 */
fun buildSpeakScript(article: Article): String {
    val parts = buildList {
        cleanForSpeech(article.headline).takeIf { it.isNotBlank() }?.let { add(it) }
        cleanForSpeech(article.summary).takeIf { it.isNotBlank() }?.let { add(it) }
        val why = article.whyItMatters?.let(::cleanForSpeech).orEmpty()
        if (why.isNotBlank()) add(why)
        article.takeaways
            .asSequence()
            .map(::cleanForSpeech)
            .filter { it.isNotBlank() }
            .take(3)
            .forEach { add(it) }
    }
    return parts.joinToString(separator = ". ")
}

fun speechLanguageTag(
    article: Article,
    preferencesLanguage: AppLanguage,
): String {
    if (looksLikeHindiContent(article.headline, article.summary)) {
        return "hi-IN"
    }
    return when (preferencesLanguage) {
        AppLanguage.Hindi -> "hi-IN"
        AppLanguage.Marathi -> "mr-IN"
        AppLanguage.Tamil -> "ta-IN"
        AppLanguage.Telugu -> "te-IN"
        AppLanguage.Bengali -> "bn-IN"
        AppLanguage.Kannada -> "kn-IN"
        AppLanguage.Malayalam -> "ml-IN"
        AppLanguage.Gujarati -> "gu-IN"
        AppLanguage.Punjabi -> "pa-IN"
        AppLanguage.Odia -> "or-IN"
        AppLanguage.Assamese -> "as-IN"
        AppLanguage.Urdu -> "ur-IN"
        AppLanguage.English -> "en-IN"
    }
}

internal fun cleanForSpeech(raw: String): String {
    var text = raw.trim()
    if (text.isEmpty()) return ""
    text = urlRegex.replace(text, " ")
    text = bracketTagRegex.replace(text, " ")
    text = text.replace('\n', ' ').replace('\r', ' ')
    text = multiSpaceRegex.replace(text, " ").trim()
    text = text.trimEnd('.', ',', ';', ':', '-', '—', ' ')
    return text
}
