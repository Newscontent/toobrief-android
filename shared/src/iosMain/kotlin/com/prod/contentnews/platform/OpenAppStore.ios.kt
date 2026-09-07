package com.prod.contentnews.platform

import platform.Foundation.NSURL
import platform.UIKit.UIApplication

actual fun openAppStoreListing() {
    // Placeholder listing until an App Store ID is configured.
    val url = NSURL.URLWithString("https://apps.apple.com/search?term=TooBrief") ?: return
    val app = UIApplication.sharedApplication
    if (app.canOpenURL(url)) {
        app.openURL(url)
    }
}
