package com.prod.contentnews.util

import android.content.Context
import android.content.Intent

/**
 * Android actual: triggers the native share chooser so users can share
 * articles to WhatsApp, Messages, Gmail, etc.
 */

private var applicationContext: Context? = null

/** Call once from ContentNewsApplication.onCreate() to register the context. */
fun initShareContext(context: Context) {
    applicationContext = context.applicationContext
}

actual fun shareArticle(url: String, title: String) {
    val ctx = applicationContext ?: return
    val shareText = "$title\n\n$url"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
        putExtra(Intent.EXTRA_SUBJECT, title)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    ctx.startActivity(Intent.createChooser(intent, "Share via").apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    })
}
