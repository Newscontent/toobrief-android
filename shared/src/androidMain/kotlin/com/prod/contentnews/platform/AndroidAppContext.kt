package com.prod.contentnews.platform

import android.annotation.SuppressLint
import android.content.Context

@SuppressLint("StaticFieldLeak")
internal object AndroidAppContext {
    @Volatile
    var application: Context? = null
}
