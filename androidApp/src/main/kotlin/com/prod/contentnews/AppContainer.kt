package com.prod.contentnews

import android.content.Context
import com.prod.contentnews.sync.WorkManagerNewsSyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer private constructor(
    context: Context,
    val apiBaseUrl: String,
    val useFakeRemote: Boolean,
    val apiKey: String,
) {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val dependencies = createAndroidAppDependencies(
        context = context,
        apiBaseUrl = apiBaseUrl,
        useFakeRemote = useFakeRemote,
        apiKey = apiKey,
    )
    private val syncScheduler = WorkManagerNewsSyncScheduler(context.applicationContext)
    private var initialized = false

    fun initialize() {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            syncScheduler.schedulePeriodicSync()
            applicationScope.launch {
                runCatching { dependencies.refreshNews() }
            }
            initialized = true
        }
    }

    companion object {
        @Volatile
        private var instance: AppContainer? = null

        fun getInstance(context: Context): AppContainer {
            val appContext = context.applicationContext
            return instance ?: synchronized(this) {
                instance ?: AppContainer(
                    context = appContext,
                    apiBaseUrl = BuildConfig.NEWS_API_BASE_URL,
                    useFakeRemote = BuildConfig.USE_FAKE_NEWS,
                    apiKey = BuildConfig.NEWS_API_KEY,
                ).also { container ->
                    container.initialize()
                    instance = container
                }
            }
        }
    }
}
