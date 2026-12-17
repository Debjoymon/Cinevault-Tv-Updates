package com.cinevault.tv

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.cinevault.tv.data.LibraryStore
import com.cinevault.tv.data.WatchNextManager
import com.cinevault.tv.network.NetworkMonitor
import com.cinevault.tv.network.TMDBService
import com.cinevault.tv.player.AudioSettingsStore
import com.cinevault.tv.player.OfflineDownloadManager
import com.cinevault.tv.ui.theme.LayoutModeStore

class CineVaultApplication : Application(), ImageLoaderFactory {
    lateinit var networkMonitor: NetworkMonitor
        private set
    lateinit var tmdbService: TMDBService
        private set
    lateinit var watchNextManager: WatchNextManager
        private set
    lateinit var libraryStore: LibraryStore
        private set
    lateinit var downloadManager: OfflineDownloadManager
        private set
    lateinit var layoutModeStore: LayoutModeStore
        private set
    lateinit var audioSettingsStore: AudioSettingsStore
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        networkMonitor = NetworkMonitor(this).also { it.start() }
        tmdbService = TMDBService(this)
        watchNextManager = WatchNextManager(this)
        libraryStore = LibraryStore(this, watchNextManager)
        downloadManager = OfflineDownloadManager(this)
        layoutModeStore = LayoutModeStore(this)
        audioSettingsStore = AudioSettingsStore(this)
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .memoryCache {
            MemoryCache.Builder(this)
                .maxSizePercent(0.22)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("coil_image_cache"))
                .maxSizeBytes(200L * 1024L * 1024L)
                .build()
        }
        .crossfade(true)
        .build()

    companion object {
        lateinit var instance: CineVaultApplication
            private set
    }
}
