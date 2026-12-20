package com.cinevault.tv.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import com.cinevault.tv.model.MediaType
import com.cinevault.tv.model.OfflineDownloadItem
import com.cinevault.tv.model.OfflineDownloadState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Protocol
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

@OptIn(UnstableApi::class)
class OfflineDownloadManager(
    context: Context,
    private val baseClientProvider: () -> OkHttpClient = { OkHttpClient() }
) {
    private val appContext = context.applicationContext
    private val prefs by lazy { appContext.getSharedPreferences("cinevault_downloads", Context.MODE_PRIVATE) }
    private val storageKey = "cinevault.tv.offlineDownloads.v1"
    private val json by lazy {
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val ioScope by lazy {
        CoroutineScope(
            SupervisorJob() + Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "CineVault-DownloadIO").apply { isDaemon = true }
            }.asCoroutineDispatcher()
        )
    }
    private var pollingJob: Job? = null
    private val hasLocalMutation = AtomicBoolean(false)

    @Volatile
    private var isMedia3Initialized = false

    private val mediaUserAgent: String by lazy {
        Util.getUserAgent(appContext, "CineVaultTV")
    }

    // Dedicated HTTP/1.1 pool for streaming playback so large progressive/HLS streams
    // are not throttled by OkHttp HTTP/2 flow-control windows or blocked by images/API/downloads.
    private fun buildMediaHttpClient(connectTimeoutSec: Long, readTimeoutSec: Long): OkHttpClient =
        baseClientProvider().newBuilder()
            .dispatcher(
                Dispatcher().apply {
                    maxRequests = 64
                    maxRequestsPerHost = 16
                }
            )
            .connectionPool(ConnectionPool(8, 2, TimeUnit.MINUTES))
            .protocols(listOf(Protocol.HTTP_1_1))
            .cache(null)
            .retryOnConnectionFailure(true)
            .connectTimeout(connectTimeoutSec, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSec, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

    private val streamHttpClient: OkHttpClient by lazy {
        buildMediaHttpClient(connectTimeoutSec = 15, readTimeoutSec = 30)
    }

    private val downloadHttpClient: OkHttpClient by lazy {
        buildMediaHttpClient(connectTimeoutSec = 20, readTimeoutSec = 30)
    }

    private val streamUpstreamDataSourceFactory: DataSource.Factory by lazy {
        DefaultDataSource.Factory(
            appContext,
            OkHttpDataSource.Factory(streamHttpClient).setUserAgent(mediaUserAgent)
        )
    }

    private val upstreamDataSourceFactory: DataSource.Factory by lazy {
        DefaultDataSource.Factory(
            appContext,
            OkHttpDataSource.Factory(downloadHttpClient).setUserAgent(mediaUserAgent)
        )
    }

    private val databaseProvider by lazy { StandaloneDatabaseProvider(appContext) }

    val downloadCache: SimpleCache by lazy {
        val dir = File(appContext.filesDir, "media3_offline_cache")
        if (!dir.exists()) dir.mkdirs()
        SimpleCache(dir, NoOpCacheEvictor(), databaseProvider)
    }

    private val streamingCacheDir: File by lazy {
        File(appContext.cacheDir, "media3_stream_cache").apply {
            if (!exists()) mkdirs()
        }
    }

    // Separate LRU-evicted cache in cacheDir so streaming chunks reduce rebuffering
    // without evicting explicit offline downloads stored in downloadCache.
    val streamingCache: SimpleCache by lazy {
        val dir = streamingCacheDir
        val usable = runCatching { dir.usableSpace }.getOrDefault(0L)
        val maxBytes = if (usable > 0L) {
            (usable / 6L).coerceIn(MIN_STREAM_CACHE_MAX_BYTES, DEFAULT_STREAM_CACHE_MAX_BYTES)
        } else {
            DEFAULT_STREAM_CACHE_MAX_BYTES
        }
        SimpleCache(dir, LeastRecentlyUsedCacheEvictor(maxBytes), databaseProvider)
    }

    val media3DownloadManager: DownloadManager by lazy {
        isMedia3Initialized = true
        DownloadManager(
            appContext,
            databaseProvider,
            downloadCache,
            upstreamDataSourceFactory,
            Executors.newFixedThreadPool(2)
        ).apply {
            maxParallelDownloads = 2
            addListener(object : DownloadManager.Listener {
                override fun onDownloadChanged(
                    downloadManager: DownloadManager,
                    download: Download,
                    finalException: Exception?
                ) {
                    syncDownloadUpdate(download, finalException)
                }

                override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) {
                    removeMetadata(download.request.id)
                }
            })
        }
    }

    private val _downloads = MutableStateFlow<List<OfflineDownloadItem>>(emptyList())
    val downloads: StateFlow<List<OfflineDownloadItem>> = _downloads.asStateFlow()

    init {
        reconcilePersistedWithMedia3()
    }

    fun buildPlaybackDataSourceFactory(): DataSource.Factory = DataSource.Factory {
        val cache = streamingCache
        val usable = runCatching { streamingCacheDir.usableSpace }.getOrDefault(0L)
        val allowWrites = usable <= 0L || usable >= MIN_FREE_SPACE_FOR_WRITES_BYTES
        val streamCacheFactory = CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(streamUpstreamDataSourceFactory)
            .setCacheWriteDataSinkFactory(
                if (allowWrites) {
                    CacheDataSink.Factory()
                        .setCache(cache)
                        .setFragmentSize(STREAM_CACHE_FRAGMENT_BYTES)
                } else {
                    null
                }
            )
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        val hasCompleted = _downloads.value.any { it.state == OfflineDownloadState.COMPLETED }
        if (hasCompleted) {
            CacheDataSource.Factory()
                .setCache(downloadCache)
                .setUpstreamDataSourceFactory(streamCacheFactory)
                .setCacheWriteDataSinkFactory(null)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                .createDataSource()
        } else {
            streamCacheFactory.createDataSource()
        }
    }

    fun downloadKey(
        tmdbId: Int,
        mediaType: MediaType,
        season: Int?,
        episode: Int?,
        sourceUrl: String
    ): String {
        if (tmdbId > 0) {
            return "${mediaType.rawValue}:$tmdbId:${season ?: 0}:${episode ?: 0}"
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(sourceUrl.toByteArray())
        val hex = digest.take(12).joinToString("") { String.format(java.util.Locale.US, "%02x", it) }
        return "url:$hex"
    }

    fun itemFor(id: String): OfflineDownloadItem? = _downloads.value.firstOrNull { it.id == id }

    fun startDownload(
        id: String,
        tmdbId: Int,
        mediaType: MediaType,
        title: String,
        subtitle: String?,
        posterPath: String?,
        sourceUrl: String
    ) {
        val existing = _downloads.value.firstOrNull { it.id == id && it.state == OfflineDownloadState.DOWNLOADING }
        if (existing != null) return

        val item = OfflineDownloadItem(
            id = id,
            tmdbId = tmdbId,
            mediaType = mediaType.rawValue,
            title = title,
            subtitle = subtitle,
            posterPath = posterPath,
            sourceURLString = sourceUrl,
            localUriString = sourceUrl,
            progress = 0.0,
            state = OfflineDownloadState.DOWNLOADING,
            errorMessage = null,
            downloadedAtMillis = System.currentTimeMillis()
        )
        val next = listOf(item) + _downloads.value.filterNot { it.id == id }
        _downloads.value = next
        persist(next)

        val lower = sourceUrl.lowercase(java.util.Locale.US)
        val reqBuilder = DownloadRequest.Builder(id, Uri.parse(sourceUrl))
        when {
            lower.contains(".m3u8") -> reqBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            lower.contains(".mpd") -> reqBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
        }
        media3DownloadManager.addDownload(reqBuilder.build())
        media3DownloadManager.resumeDownloads()
        ensurePolling()
    }

    fun cancelOrDelete(id: String) {
        if (isMedia3Initialized || _downloads.value.isNotEmpty()) {
            runCatching { media3DownloadManager.removeDownload(id) }
        }
        removeMetadata(id)
    }

    fun clearAll() {
        if (isMedia3Initialized || _downloads.value.isNotEmpty()) {
            runCatching { media3DownloadManager.removeAllDownloads() }
        }
        _downloads.value = emptyList()
        persist(emptyList())
    }

    private fun removeMetadata(id: String) {
        val next = _downloads.value.filterNot { it.id == id }
        _downloads.value = next
        persist(next)
    }

    private fun syncDownloadUpdate(download: Download, finalException: Exception?) {
        val id = download.request.id
        val current = _downloads.value.toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return

        val pct = (download.percentDownloaded.takeIf { it >= 0f } ?: 0f) / 100.0
        val mappedState = when (download.state) {
            Download.STATE_COMPLETED -> OfflineDownloadState.COMPLETED
            Download.STATE_FAILED -> OfflineDownloadState.FAILED
            Download.STATE_REMOVING -> {
                current.removeAt(idx)
                _downloads.value = current
                persist(current)
                return
            }
            else -> OfflineDownloadState.DOWNLOADING
        }

        current[idx] = current[idx].copy(
            progress = if (mappedState == OfflineDownloadState.COMPLETED) 1.0 else pct.coerceIn(0.0, 1.0),
            state = mappedState,
            errorMessage = if (mappedState == OfflineDownloadState.FAILED) {
                finalException?.localizedMessage ?: "Download failed"
            } else null,
            downloadedAtMillis = if (mappedState == OfflineDownloadState.COMPLETED) {
                System.currentTimeMillis()
            } else current[idx].downloadedAtMillis
        )
        _downloads.value = current
        persist(current)
    }

    private fun ensurePolling() {
        if (pollingJob?.isActive == true) return
        pollingJob = scope.launch {
            while (isActive) {
                val active = media3DownloadManager.currentDownloads
                if (active.isEmpty()) break
                var changed = false
                val list = _downloads.value.toMutableList()
                for (dl in active) {
                    val idx = list.indexOfFirst { it.id == dl.request.id }
                    if (idx >= 0 && dl.percentDownloaded >= 0f) {
                        val p = (dl.percentDownloaded / 100.0).coerceIn(0.0, 1.0)
                        if (kotlin.math.abs(list[idx].progress - p) >= 0.01) {
                            list[idx] = list[idx].copy(progress = p)
                            changed = true
                        }
                    }
                }
                if (changed) {
                    _downloads.value = list
                }
                delay(750L)
            }
        }
    }

    private fun reconcilePersistedWithMedia3() {
        ioScope.launch {
            val persisted = loadPersisted()
            if (persisted.isEmpty()) return@launch
            val current = persisted.toMutableList()
            val dm = media3DownloadManager
            var changed = false
            for (i in current.indices) {
                val item = current[i]
                val dl = runCatching { dm.downloadIndex.getDownload(item.id) }.getOrNull()
                if (dl != null) {
                    when (dl.state) {
                        Download.STATE_COMPLETED -> if (item.state != OfflineDownloadState.COMPLETED) {
                            current[i] = item.copy(state = OfflineDownloadState.COMPLETED, progress = 1.0)
                            changed = true
                        }
                        Download.STATE_FAILED -> if (item.state != OfflineDownloadState.FAILED) {
                            current[i] = item.copy(state = OfflineDownloadState.FAILED, errorMessage = "Download failed")
                            changed = true
                        }
                        else -> Unit
                    }
                } else if (item.state == OfflineDownloadState.DOWNLOADING) {
                    current[i] = item.copy(state = OfflineDownloadState.FAILED, errorMessage = "Download interrupted")
                    changed = true
                }
            }
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                if (!hasLocalMutation.get()) {
                    _downloads.value = current
                    if (changed) {
                        persist(current)
                    }
                }
                if (dm.currentDownloads.isNotEmpty()) {
                    ensurePolling()
                }
            }
        }
    }

    private fun loadPersisted(): List<OfflineDownloadItem> = runCatching {
        prefs.getString(storageKey, null)?.let { json.decodeFromString<List<OfflineDownloadItem>>(it) }
    }.getOrNull() ?: emptyList()

    private fun persist(list: List<OfflineDownloadItem>) {
        hasLocalMutation.set(true)
        val snapshot = list.toList()
        ioScope.launch {
            prefs.edit().putString(storageKey, json.encodeToString(snapshot)).apply()
        }
    }

    companion object {
        private const val MIN_STREAM_CACHE_MAX_BYTES = 64L * 1024L * 1024L
        private const val DEFAULT_STREAM_CACHE_MAX_BYTES = 512L * 1024L * 1024L
        private const val MIN_FREE_SPACE_FOR_WRITES_BYTES = 128L * 1024L * 1024L
        private const val STREAM_CACHE_FRAGMENT_BYTES = 2L * 1024L * 1024L
    }
}
