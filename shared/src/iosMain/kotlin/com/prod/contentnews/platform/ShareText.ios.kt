package com.prod.contentnews.platform

import com.prod.contentnews.core.model.Article

actual fun shareText(title: String, text: String) {
    // iOS share sheet can be wired later; no-op for now.
}

actual fun shareImageWithText(title: String, text: String, imagePath: String) {
    // iOS image share can be wired later; no-op for now.
}

actual suspend fun shareArticleToWhatsApp(
    article: Article,
    apiBaseUrl: String,
    referrerUserId: String?,
) {
    // iOS image share can be wired later; no-op for now.
}
