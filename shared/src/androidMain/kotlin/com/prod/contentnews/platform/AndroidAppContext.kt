package com.prod.contentnews.platform

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import java.lang.ref.WeakReference

@SuppressLint("StaticFieldLeak")
object AndroidAppContext {
    @Volatile
    var application: Context? = null

    @Volatile
    private var activityRef: WeakReference<Activity>? = null

    fun setCurrentActivity(activity: Activity?) {
        activityRef = activity?.let { WeakReference(it) }
    }

    fun currentActivity(): Activity? = activityRef?.get()
}
