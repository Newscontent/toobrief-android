package com.prod.contentnews

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.ktor3.KtorNetworkFetcherFactory
import com.prod.contentnews.core.network.createImageHttpClient
import okio.FileSystem
import platform.UIKit.UIViewController

fun MainViewController(deepLinkArticleId: String? = null): UIViewController =
    ComposeUIViewController {
        remember {
            setupIosImageLoader()
            true
        }
        val dependencies = remember { createIosAppDependencies() }
        App(
            dependencies = dependencies,
            deepLinkArticleId = deepLinkArticleId,
        )
    }

private fun setupIosImageLoader() {
    SingletonImageLoader.setSafe { context ->
        ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }
            .components {
                add(
                    KtorNetworkFetcherFactory(
                        httpClient = { createImageHttpClient(IosBuildConfig.NEWS_API_KEY) },
                    ),
                )
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "coil3_image_cache")
                    .maxSizeBytes(256L * 1024L * 1024L)
                    .build()
            }
            .build()
    }
}
