package com.cinevault.tv

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.cinevault.tv.data.LibraryStore
import com.cinevault.tv.data.TrailerRepository
import com.cinevault.tv.data.WatchNextManager
import com.cinevault.tv.network.NetworkMonitor
import com.cinevault.tv.network.TMDBService
import com.cinevault.tv.player.AudioSettingsStore
import com.cinevault.tv.player.OfflineDownloadManager
import com.cinevault.tv.player.SourceFilterStore
import com.cinevault.tv.player.SubtitleSettingsStore
import com.cinevault.tv.ui.theme.LayoutModeStore
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class CineVaultApplication : Application(), ImageLoaderFactory {
    val baseOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    val tmdbOkHttpClient: OkHttpClient by lazy {
        baseOkHttpClient.newBuilder()
            .cache(Cache(cacheDir.resolve("tmdb_http_cache"), 16L * 1024L * 1024L))
            .callTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    val networkMonitor: NetworkMonitor by lazy { NetworkMonitor(this).also { it.start() } }
    val tmdbService: TMDBService by lazy { TMDBService(this) { tmdbOkHttpClient } }
    val trailerRepository: TrailerRepository by lazy { TrailerRepository(tmdbService) }
    val watchNextManager: WatchNextManager by lazy { WatchNextManager(this) }
    val libraryStore: LibraryStore by lazy { LibraryStore(this) { watchNextManager } }
    val downloadManager: OfflineDownloadManager by lazy { OfflineDownloadManager(this) { baseOkHttpClient } }
    val layoutModeStore: LayoutModeStore by lazy { LayoutModeStore(this) }
    val audioSettingsStore: AudioSettingsStore by lazy { AudioSettingsStore(this) }
    val sourceFilterStore: SourceFilterStore by lazy { SourceFilterStore(this) }
    val subtitleSettingsStore: SubtitleSettingsStore by lazy { SubtitleSettingsStore(this) }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient {
            // Reuse OkHttp connection pool/dispatcher while keeping Coil's DiskCache as the single image cache.
            baseOkHttpClient.newBuilder().cache(null).build()
        }
        .memoryCache {
            MemoryCache.Builder(this)
                .maxSizePercent(0.25)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("coil_image_cache"))
                .maxSizeBytes(200L * 1024L * 1024L)
                .build()
        }
        .allowHardware(true)
        .allowRgb565(true)
        .respectCacheHeaders(false)
        .crossfade(true)
        .build()

    companion object {
        lateinit var instance: CineVaultApplication
            private set
    }
}
