package com.prod.contentnews

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.crossfade
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.prod.contentnews.core.network.createImageHttpClient
import com.prod.contentnews.push.PushTokenRegistrar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okio.Path.Companion.toOkioPath

class ContentNewsApplication : Application(), SingletonImageLoader.Factory {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        SingletonImageLoader.setSafe { context -> newImageLoader(context) }
        if (BuildConfig.ENABLE_FIREBASE) {
            runCatching { initializeFirebase() }
                .onFailure { error ->
                    android.util.Log.w("ContentNewsApp", "Firebase init skipped", error)
                }
        }
        appContainer = AppContainer.getInstance(this)
    }

    private fun initializeFirebase() {
        if (FirebaseApp.getApps(this).isEmpty()) {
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
        }

        if (BuildConfig.ENABLE_FIREBASE) {
            applicationScope.launch {
                runCatching { PushTokenRegistrar.registerIfAvailable(this@ContentNewsApplication) }
            }
            // Auto events (first_open, session_start) flow to the linked GA4 Android stream.
            runCatching {
                FirebaseAnalytics.getInstance(this).setAnalyticsCollectionEnabled(true)
            }
        }
        if (BuildConfig.ENABLE_CRASHLYTICS) {
            FirebaseCrashlytics.getInstance()
                .setCrashlyticsCollectionEnabled(!BuildConfig.DEBUG)
        }
    }

    override fun newImageLoader(context: Context): ImageLoader {
        val builder = ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }
            .components {
                add(
                    KtorNetworkFetcherFactory(
                        httpClient = { createImageHttpClient(BuildConfig.NEWS_API_KEY) },
                    ),
                )
            }
            .crossfade(false)

        runCatching {
            val cacheDir = context.cacheDir.resolve("image_cache").apply { mkdirs() }
            builder.diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.toOkioPath())
                    .maxSizeBytes(256L * 1024L * 1024L)
                    .build()
            }
        }.onFailure { error ->
            android.util.Log.w("ContentNewsApp", "Disk image cache disabled", error)
        }

        return builder.build()
    }

    companion object {
        fun from(context: Context): ContentNewsApplication =
            context.applicationContext as ContentNewsApplication
    }
}
