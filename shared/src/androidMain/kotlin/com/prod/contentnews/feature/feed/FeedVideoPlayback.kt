package com.prod.contentnews.feature.feed

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Shared disk cache + small ExoPlayer pool for Videos hub Shorts-style playback.
 * Adjacent clips hit [SimpleCache] so swipe-to-next starts without a cold download.
 */
@OptIn(UnstableApi::class)
object FeedVideoPlayback {
    private const val TAG = "FeedVideoPlayback"
    private const val CACHE_BYTES = 120L * 1024 * 1024
    // Match Videos VerticalPager beyondViewportPageCount=2 (active + 2 neighbors).
    private const val POOL_SIZE = 3
    private const val PREFETCH_BYTES = 512 * 1024

    private val lock = Any()
    @Volatile private var appContext: Context? = null
    @Volatile private var simpleCache: SimpleCache? = null
    @Volatile private var cacheDataSourceFactory: CacheDataSource.Factory? = null
    @Volatile private var pool: Array<PooledPlayer?>? = null
    private val ephemeral = mutableMapOf<String, ExoPlayer>()

    private val prefetchExecutor = Executors.newFixedThreadPool(2)
    private val prefetching = mutableSetOf<String>()
    private val mainHandler = Handler(Looper.getMainLooper())

    private data class PooledPlayer(
        val player: ExoPlayer,
        var url: String? = null,
        var refCount: Int = 0,
        var lastUsedAtMs: Long = 0L,
    )

    fun ensureInitialized(context: Context) {
        if (simpleCache != null && pool != null) return
        synchronized(lock) {
            if (simpleCache != null && pool != null) return
            val app = context.applicationContext
            appContext = app
            val cacheDir = File(app.cacheDir, "feed_video_cache")
            if (!cacheDir.exists()) cacheDir.mkdirs()
            val cache = SimpleCache(
                cacheDir,
                LeastRecentlyUsedCacheEvictor(CACHE_BYTES),
                StandaloneDatabaseProvider(app),
            )
            val upstream = DefaultHttpDataSource.Factory()
                .setConnectTimeoutMs(8_000)
                .setReadTimeoutMs(8_000)
                .setAllowCrossProtocolRedirects(true)
            val factory = CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(upstream)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
            simpleCache = cache
            cacheDataSourceFactory = factory
            pool = Array(POOL_SIZE) { PooledPlayer(createPlayer(app, factory)) }
            Log.i(TAG, "initialized cache_bytes=$CACHE_BYTES pool=$POOL_SIZE")
        }
    }

    private fun createPlayer(
        context: Context,
        dataSourceFactory: CacheDataSource.Factory,
    ): ExoPlayer {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs */ 1_500,
                /* maxBufferMs */ 5_000,
                /* bufferForPlaybackMs */ 250,
                /* bufferForPlaybackAfterRebufferMs */ 500,
            )
            .build()
        return ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ONE
                playWhenReady = false
            }
    }

    /**
     * Acquire a pooled player for [url]. May reuse an existing slot already prepared
     * for this URL, or the least-recently-used free slot.
     */
    fun acquire(context: Context, url: String): ExoPlayer {
        ensureInitialized(context)
        val trimmed = url.trim()
        synchronized(lock) {
            val slots = pool ?: error("pool not initialized")
            val factory = cacheDataSourceFactory ?: error("cache factory missing")

            slots.firstOrNull { it?.url == trimmed }?.let { hit ->
                hit.refCount += 1
                hit.lastUsedAtMs = System.currentTimeMillis()
                return hit.player
            }
            ephemeral[trimmed]?.let { return it }

            val free = slots
                .filterNotNull()
                .filter { it.refCount == 0 }
                .minByOrNull { it.lastUsedAtMs }

            if (free != null) {
                if (free.url != trimmed) {
                    free.player.stop()
                    free.player.clearMediaItems()
                    free.player.setMediaItem(MediaItem.fromUri(trimmed))
                    free.player.prepare()
                    free.url = trimmed
                }
                free.refCount += 1
                free.lastUsedAtMs = System.currentTimeMillis()
                return free.player
            }

            // Pool busy — ephemeral player still uses the shared disk cache.
            val standalone = createPlayer(context.applicationContext, factory).apply {
                setMediaItem(MediaItem.fromUri(trimmed))
                prepare()
            }
            ephemeral[trimmed] = standalone
            return standalone
        }
    }

    fun release(url: String) {
        val trimmed = url.trim()
        synchronized(lock) {
            ephemeral.remove(trimmed)?.let { player ->
                player.playWhenReady = false
                player.stop()
                player.release()
                return
            }
            pool?.forEach { slot ->
                if (slot != null && slot.url == trimmed && slot.refCount > 0) {
                    slot.refCount -= 1
                    if (slot.refCount == 0) {
                        slot.player.playWhenReady = false
                        slot.player.pause()
                    }
                }
            }
        }
    }

    /** Prefetch the first ~512KB of each URL into [SimpleCache] (next 1–2 clips). */
    fun prefetch(context: Context, urls: List<String>) {
        if (urls.isEmpty()) return
        ensureInitialized(context)
        val factory = cacheDataSourceFactory ?: return
        val startedAt = System.currentTimeMillis()
        for (raw in urls.take(2)) {
            val url = raw.trim()
            if (url.isBlank()) continue
            val shouldRun = synchronized(lock) {
                if (url in prefetching) false
                else {
                    prefetching += url
                    true
                }
            }
            if (!shouldRun) continue
            prefetchExecutor.execute {
                val ok = AtomicBoolean(false)
                try {
                    val dataSpec = androidx.media3.datasource.DataSpec(
                        android.net.Uri.parse(url),
                        /* position= */ 0,
                        /* length= */ PREFETCH_BYTES.toLong(),
                    )
                    val dataSource = factory.createDataSource()
                    CacheWriter(
                        dataSource,
                        dataSpec,
                        /* temporaryBuffer= */ null,
                        /* progressListener= */ null,
                    ).cache()
                    ok.set(true)
                } catch (error: Exception) {
                    Log.d(TAG, "prefetch failed url=$url msg=${error.message}")
                } finally {
                    synchronized(lock) { prefetching.remove(url) }
                    val elapsed = System.currentTimeMillis() - startedAt
                    Log.d(TAG, "prefetch done ok=${ok.get()} elapsed_ms=$elapsed")
                }
            }
        }
    }

    fun setSound(player: ExoPlayer, enabled: Boolean) {
        mainHandler.post { player.volume = if (enabled) 1f else 0f }
    }
}
