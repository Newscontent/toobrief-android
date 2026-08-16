package com.prod.contentnews.platform

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.util.buildWhatsAppShareText
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.Foundation.NSData
import platform.Foundation.NSURL
import platform.Foundation.dataWithContentsOfURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIImage
import platform.UIKit.UIPopoverArrowDirectionAny
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.popoverPresentationController

private val shareScope = MainScope()

actual fun shareText(title: String, text: String) {
    shareScope.launch {
        presentShare(listOf(text))
    }
}

actual fun shareImageWithText(title: String, text: String, imagePath: String) {
    shareScope.launch {
        val image = UIImage.imageWithContentsOfFile(imagePath)
        if (image != null) {
            presentShare(listOf(image, text))
        } else {
            presentShare(listOf(text))
        }
    }
}

actual suspend fun shareArticleToWhatsApp(
    article: Article,
    apiBaseUrl: String,
    referrerUserId: String?,
) {
    val caption = buildWhatsAppShareText(article, referrerUserId)
    val imageUrl = article.posterUrl ?: article.imageUrl ?: article.thumbnailUrl
    val image = if (!imageUrl.isNullOrBlank()) {
        withContext(Dispatchers.Default) {
            val url = NSURL.URLWithString(imageUrl) ?: return@withContext null
            val data = NSData.dataWithContentsOfURL(url) ?: return@withContext null
            UIImage.imageWithData(data)
        }
    } else {
        null
    }
    withContext(Dispatchers.Main) {
        if (image != null) {
            presentShare(listOf(image, caption))
        } else {
            presentShare(listOf(caption))
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun presentShare(items: List<Any>) {
    val presenter = rootViewController() ?: return
    val controller = UIActivityViewController(
        activityItems = items,
        applicationActivities = null,
    )
    controller.popoverPresentationController?.apply {
        sourceView = presenter.view
        permittedArrowDirections = UIPopoverArrowDirectionAny
    }
    presenter.presentViewController(controller, animated = true, completion = null)
}

private fun rootViewController(): UIViewController? {
    val app = UIApplication.sharedApplication
    val windows = app.windows.mapNotNull { it as? UIWindow }
    val keyWindow = windows.firstOrNull { it.isKeyWindow() } ?: windows.firstOrNull()
    var controller = keyWindow?.rootViewController
    while (controller?.presentedViewController != null) {
        controller = controller.presentedViewController
    }
    return controller
}
