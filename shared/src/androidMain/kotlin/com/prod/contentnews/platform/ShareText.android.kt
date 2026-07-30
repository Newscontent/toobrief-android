package com.prod.contentnews.platform

import android.content.Intent
import androidx.core.content.FileProvider
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.util.buildWhatsAppShareText
import java.io.File

actual fun shareText(title: String, text: String) {
    val context = AndroidAppContext.application ?: return
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val chooser = Intent.createChooser(intent, title).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
}

actual fun shareImageWithText(title: String, text: String, imagePath: String) {
    val context = AndroidAppContext.application ?: return
    val file = File(imagePath)
    if (!file.exists() || file.length() <= 0L) {
        shareText(title, text)
        return
    }
    val uri = runCatching {
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
    }.getOrElse {
        shareText(title, text)
        return
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        clipData = android.content.ClipData.newUri(context.contentResolver, title, uri)
    }
    val chooser = Intent.createChooser(intent, title).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(chooser) }
}

actual suspend fun shareArticleToWhatsApp(article: Article, apiBaseUrl: String) {
    val caption = buildWhatsAppShareText(article)
    val path = runCatching {
        ShareStoryCardRenderer.renderToCache(article, apiBaseUrl)
    }.getOrNull()
    if (!path.isNullOrBlank()) {
        shareImageWithText(
            title = article.headline,
            text = caption,
            imagePath = path,
        )
    } else {
        shareText(title = article.headline, text = caption)
    }
}
