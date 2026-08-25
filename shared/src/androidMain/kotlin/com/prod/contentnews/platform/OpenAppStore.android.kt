package com.prod.contentnews.platform

import android.content.Intent
import android.net.Uri

actual fun openAppStoreListing() {
    val context = AndroidAppContext.application ?: return
    val packageName = context.packageName
    val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val webIntent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("https://play.google.com/store/apps/details?id=$packageName"),
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(marketIntent) }.onFailure {
        runCatching { context.startActivity(webIntent) }
    }
}
