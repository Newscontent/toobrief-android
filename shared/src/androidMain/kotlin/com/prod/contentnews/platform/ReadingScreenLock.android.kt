package com.prod.contentnews.platform

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager

actual fun isReadingScreenLocked(): Boolean {
    val context = AndroidAppContext.application ?: return false
    val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    return power?.isInteractive == false || keyguard?.isKeyguardLocked == true
}
