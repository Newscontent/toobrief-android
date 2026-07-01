package com.prod.contentnews

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.crashlytics.FirebaseCrashlytics

class ContentNewsApplication : Application() {
    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.ENABLE_CRASHLYTICS) {
            FirebaseApp.initializeApp(this)
            FirebaseCrashlytics.getInstance()
                .setCrashlyticsCollectionEnabled(!BuildConfig.DEBUG)
        }
        appContainer = AppContainer.getInstance(this)
    }

    companion object {
        fun from(context: android.content.Context): ContentNewsApplication =
            context.applicationContext as ContentNewsApplication
    }
}
