package com.prod.contentnews.platform

import com.prod.contentnews.core.model.Article

/**
 * Opens the platform share sheet with [title] and [text] (typically headline + URL).
 */
expect fun shareText(title: String, text: String)

/**
 * Opens the share sheet with an image file plus caption text (TooBrief WhatsApp card).
 * [imagePath] is an absolute filesystem path to a PNG/JPEG the app wrote to cache.
 */
expect fun shareImageWithText(title: String, text: String, imagePath: String)

/**
 * Renders a branded story card and shares it with a short CTA caption.
 * Prefers WhatsApp when installed. [referrerUserId] is embedded in the share deep link.
 */
expect suspend fun shareArticleToWhatsApp(
    article: Article,
    apiBaseUrl: String,
    referrerUserId: String? = null,
)
