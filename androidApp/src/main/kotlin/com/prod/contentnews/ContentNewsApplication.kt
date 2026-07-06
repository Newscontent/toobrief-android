package com.prod.contentnews

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.prod.contentnews.core.network.createImageHttpClient

class ContentNewsApplication : Application(), SingletonImageLoader.Factory {
    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        SingletonImageLoader.setSafe { context -> newImageLoader(context) }
        if (BuildConfig.ENABLE_FIREBASE) {
            initializeFirebase()
        }
        appContainer = AppContainer.getInstance(this)
    }

    private fun initializeFirebase() {
        if (FirebaseApp.getApps(this).isNotEmpty()) return

        if (BuildConfig.FIREBASE_APP_ID.isNotBlank()) {
            FirebaseApp.initializeApp(
                this,
                FirebaseOptions.Builder()
                    .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                    .setApiKey(BuildConfig.FIREBASE_API_KEY)
                    .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                    .build(),
            )
        } else {
            FirebaseApp.initializeApp(this)
        }

        if (BuildConfig.ENABLE_CRASHLYTICS) {
            FirebaseCrashlytics.getInstance()
                .setCrashlyticsCollectionEnabled(!BuildConfig.DEBUG)
        }
    }

    override fun newImageLoader(context: Context): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(
                    KtorNetworkFetcherFactory(
                        httpClient = { createImageHttpClient(BuildConfig.NEWS_API_KEY) },
                    ),
                )
            }
            .crossfade(false)
            .build()

    companion object {
        fun from(context: Context): ContentNewsApplication =
            context.applicationContext as ContentNewsApplication
    }
}
