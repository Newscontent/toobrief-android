package com.prod.contentnews.platform

import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.util.buildWhatsAppShareText
import java.io.File

private const val WHATSAPP_PACKAGE = "com.whatsapp"
private const val WHATSAPP_BUSINESS_PACKAGE = "com.whatsapp.w4b"

actual fun shareText(title: String, text: String) {
    val context = AndroidAppContext.application ?: return
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        preferWhatsAppPackage(context.packageManager)
    }
    startShare(context, intent, title)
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
        preferWhatsAppPackage(context.packageManager)
    }
    startShare(context, intent, title)
}

actual suspend fun shareArticleToWhatsApp(
    article: Article,
    apiBaseUrl: String,
    referrerUserId: String?,
) {
    val caption = buildWhatsAppShareText(article, referrerUserId)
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

private fun Intent.preferWhatsAppPackage(packageManager: PackageManager) {
    val target = listOf(WHATSAPP_PACKAGE, WHATSAPP_BUSINESS_PACKAGE).firstOrNull { pkg ->
        runCatching { packageManager.getPackageInfo(pkg, 0) }.isSuccess
    }
    if (target != null) {
        setPackage(target)
    }
}

private fun startShare(context: android.content.Context, intent: Intent, title: String) {
    val launch = if (intent.`package` != null) {
        intent
    } else {
        Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    runCatching { context.startActivity(launch) }.onFailure {
        // WhatsApp targeted but failed — fall back to system chooser.
        if (intent.`package` != null) {
            intent.`package` = null
            val chooser = Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching { context.startActivity(chooser) }
        }
    }
}
