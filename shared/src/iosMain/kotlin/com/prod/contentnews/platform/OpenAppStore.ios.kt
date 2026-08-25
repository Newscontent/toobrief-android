package com.prod.contentnews.platform

import platform.Foundation.NSURL
import platform.UIKit.UIApplication

actual fun openAppStoreListing() {
    val url = NSURL.URLWithString("https://eyenewz.com") ?: return
    val app = UIApplication.sharedApplication
    if (app.canOpenURL(url)) {
        app.openURL(url)
    }
}
