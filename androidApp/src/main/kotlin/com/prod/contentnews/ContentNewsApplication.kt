package com.prod.contentnews

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.prod.contentnews.push.PushTokenRegistrar
import com.prod.contentnews.util.refererForImageUrl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import java.util.concurrent.TimeUnit

class ContentNewsApplication : Application(), SingletonImageLoader.Factory {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var appContainer: AppContainer
        private set

    private val imageHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            // Network interceptor runs on every hop (including 302 → CDN).
            .addNetworkInterceptor(PublisherImageRefererInterceptor)
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        com.prod.contentnews.feature.settings.GoogleSignInConfiguration.webClientId =
            BuildConfig.GOOGLE_WEB_CLIENT_ID
        SingletonImageLoader.setSafe { context -> newImageLoader(context) }
        if (BuildConfig.ENABLE_FIREBASE) {
            runCatching { initializeFirebase() }
                .onFailure { error ->
                    android.util.Log.w("TooBriefApp", "Firebase init skipped", error)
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
                        .setGcmSenderId(BuildConfig.FIREBASE_APP_ID.split(':').getOrNull(1).orEmpty())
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
                add(OkHttpNetworkFetcherFactory(callFactory = { imageHttpClient }))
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
            android.util.Log.w("TooBriefApp", "Disk image cache disabled", error)
        }

        return builder.build()
    }

    companion object {
        fun from(context: Context): ContentNewsApplication =
            context.applicationContext as ContentNewsApplication
    }
}

/**
 * Akamai / publisher CDNs reject hotlinks unless Referer matches the news site.
 * Must be a *network* interceptor so 302s from our image proxy still get a Referer
 * on the final CDN hop.
 */
private object PublisherImageRefererInterceptor : Interceptor {
    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36"

    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val request = chain.request()
        val url = request.url.toString()
        val referer = refererForImageUrl(url)
            ?: return chain.proceed(request)
        val next = request.newBuilder()
            .header("Referer", referer)
            .header("User-Agent", BROWSER_UA)
            .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
            .build()
        return chain.proceed(next)
    }
}
