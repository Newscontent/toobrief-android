package com.prod.contentnews.platform

// Android is the current release scope; iOS lock detection requires device validation.
actual fun isReadingScreenLocked(): Boolean = false
