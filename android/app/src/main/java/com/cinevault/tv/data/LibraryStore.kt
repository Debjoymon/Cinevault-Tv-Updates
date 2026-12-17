package com.cinevault.tv.data

import android.content.Context
import com.cinevault.tv.model.InstalledAddon
import com.cinevault.tv.model.LibraryEntry
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.MediaType
import com.cinevault.tv.model.PlaybackProgressItem
import com.cinevault.tv.model.RecentHistoryItem
import com.cinevault.tv.model.StremioManifest
import com.cinevault.tv.model.WatchTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.URI
import java.util.concurrent.Executors

enum class LibraryTabKind(val label: String) {
    WATCHLIST("Watchlist"),
    FAVORITES("Favorites"),
    WATCHED("Watched"),
    RECENT("Recent"),
    DOWNLOADS("Downloads")
}

enum class LibrarySortMode(val label: String) {
    RECENT("Recently Updated"),
    RATING("Highest Rated"),
    YEAR("Release Year")
}

class LibraryStore(
    context: Context,
    private val watchNextManagerProvider: () -> WatchNextManager? = { null }
) {
    private val appContext = context.applicationContext
    private val prefs by lazy { appContext.getSharedPreferences("cinevault_library", Context.MODE_PRIVATE) }
    private val watchNextManager: WatchNextManager?
        get() = watchNextManagerProvider()
    private val json by lazy {
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }

    // Single-threaded background executor preserves strict write ordering without blocking the main thread.
    private val ioScope by lazy {
        CoroutineScope(
            SupervisorJob() + Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "CineVault-LibraryIO").apply { isDaemon = true }
            }.asCoroutineDispatcher()
        )
    }

    private val stateLock = Any()
    private var entriesDirty = false
    private var recentDirty = false
    private var continueDirty = false
    private var searchesDirty = false
    private var addonsDirty = false
    private var dismissedDirty = false

    private val entriesKey = "cinevault.tv.library.entries.v1"
    private val recentKey = "cinevault.tv.library.recent.v1"
    private val continueWatchingKey = "cinevault.tv.library.continueWatching.v1"
    private val searchesKey = "cinevault.tv.searches.v1"
    private val addonsKey = "cinevault.tv.addons.v1"
    private val dismissedKey = "cinevault.tv.dismissed.v1"

    private val _entries = MutableStateFlow<Map<String, LibraryEntry>>(emptyMap())
    val entries: StateFlow<Map<String, LibraryEntry>> = _entries.asStateFlow()

    private val _recentHistory = MutableStateFlow<List<RecentHistoryItem>>(emptyList())
    val recentHistory: StateFlow<List<RecentHistoryItem>> = _recentHistory.asStateFlow()

    private val _continueWatching = MutableStateFlow<List<PlaybackProgressItem>>(emptyList())
    val continueWatching: StateFlow<List<PlaybackProgressItem>> = _continueWatching.asStateFlow()

    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    private val _addons = MutableStateFlow<List<InstalledAddon>>(emptyList())
    val addons: StateFlow<List<InstalledAddon>> = _addons.asStateFlow()

    private val _dismissedIds = MutableStateFlow<Set<String>>(emptySet())
    val dismissedIds: StateFlow<Set<String>> = _dismissedIds.asStateFlow()

    private val _isHydrated = MutableStateFlow(false)
    val isHydrated: StateFlow<Boolean> = _isHydrated.asStateFlow()

    init {
        ioScope.launch {
            val loadedEntries = loadEntries()
            val loadedRecent = loadRecent()
            val loadedContinue = loadContinueWatching()
            val loadedSearches = loadSearches()
            val loadedAddons = loadAddons()
            val loadedDismissed = loadDismissed()
            synchronized(stateLock) {
                if (!entriesDirty) _entries.value = loadedEntries
                if (!recentDirty) _recentHistory.value = loadedRecent
                if (!continueDirty) _continueWatching.value = loadedContinue
                if (!searchesDirty) _recentSearches.value = loadedSearches
                if (!addonsDirty) _addons.value = loadedAddons
                if (!dismissedDirty) _dismissedIds.value = loadedDismissed
                _isHydrated.value = true
            }
        }
    }

    private fun loadEntries(): Map<String, LibraryEntry> = runCatching {
        prefs.getString(entriesKey, null)?.let { json.decodeFromString<Map<String, LibraryEntry>>(it) }
    }.getOrNull() ?: emptyMap()

    private fun loadRecent(): List<RecentHistoryItem> = runCatching {
        prefs.getString(recentKey, null)?.let { json.decodeFromString<List<RecentHistoryItem>>(it) }
    }.getOrNull() ?: emptyList()

    private fun loadContinueWatching(): List<PlaybackProgressItem> = runCatching {
        prefs.getString(continueWatchingKey, null)?.let { json.decodeFromString<List<PlaybackProgressItem>>(it) }
    }.getOrNull() ?: emptyList()

    private fun loadSearches(): List<String> = runCatching {
        prefs.getString(searchesKey, null)?.let { json.decodeFromString<List<String>>(it) }
    }.getOrNull() ?: emptyList()

    private fun loadAddons(): List<InstalledAddon> = runCatching {
        prefs.getString(addonsKey, null)?.let { json.decodeFromString<List<InstalledAddon>>(it) }
    }.getOrNull() ?: emptyList()

    private fun loadDismissed(): Set<String> = runCatching {
        prefs.getString(dismissedKey, null)?.let { json.decodeFromString<Set<String>>(it) }
    }.getOrNull() ?: emptySet()

    private fun persistEntries(map: Map<String, LibraryEntry>) {
        synchronized(stateLock) { entriesDirty = true }
        val snapshot = map.toMap()
        ioScope.launch { prefs.edit().putString(entriesKey, json.encodeToString(snapshot)).apply() }
    }

    private fun persistRecent(list: List<RecentHistoryItem>) {
        synchronized(stateLock) { recentDirty = true }
        val snapshot = list.toList()
        ioScope.launch { prefs.edit().putString(recentKey, json.encodeToString(snapshot)).apply() }
    }

    private fun persistContinueWatching(list: List<PlaybackProgressItem>) {
        synchronized(stateLock) { continueDirty = true }
        val snapshot = list.toList()
        ioScope.launch { prefs.edit().putString(continueWatchingKey, json.encodeToString(snapshot)).apply() }
    }

    private fun persistSearches(list: List<String>) {
        synchronized(stateLock) { searchesDirty = true }
        val snapshot = list.toList()
        ioScope.launch { prefs.edit().putString(searchesKey, json.encodeToString(snapshot)).apply() }
    }

    private fun persistAddons(list: List<InstalledAddon>) {
        synchronized(stateLock) { addonsDirty = true }
        val snapshot = list.toList()
        ioScope.launch { prefs.edit().putString(addonsKey, json.encodeToString(snapshot)).apply() }
    }

    private fun persistDismissed(ids: Set<String>) {
        synchronized(stateLock) { dismissedDirty = true }
        val snapshot = ids.toSet()
        ioScope.launch { prefs.edit().putString(dismissedKey, json.encodeToString(snapshot)).apply() }
    }

    fun dismissItem(item: MediaItem) {
        val key = keyFor(item)
        if (_dismissedIds.value.contains(key)) return
        val next = _dismissedIds.value + key
        _dismissedIds.value = next
        persistDismissed(next)
    }

    fun clearDismissed() {
        _dismissedIds.value = emptySet()
        persistDismissed(emptySet())
    }

    // MARK: - Playback Progress

    fun savePlaybackProgress(
        target: WatchTarget,
        streamURL: String,
        streamTitle: String,
        positionSeconds: Double,
        durationSeconds: Double
    ) {
        if (target.tmdbId <= 0 || positionSeconds < 5.0 || durationSeconds <= 30.0) return
        val mediaKey = "${target.mediaType.rawValue}:${target.tmdbId}"
        val fraction = positionSeconds / durationSeconds

        if (fraction >= 0.95 && target.mediaType == MediaType.MOVIE) {
            val next = _continueWatching.value.filterNot { it.id == mediaKey }
            _continueWatching.value = next
            persistContinueWatching(next)
            watchNextManager?.removeWatchNext(mediaKey)
            return
        }

        val backdropPath = target.backdropURL?.let { url ->
            runCatching { URI(url).path.substringAfterLast('/') }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { "/$it" }
        }

        val item = PlaybackProgressItem(
            tmdbId = target.tmdbId,
            mediaType = target.mediaType.rawValue,
            title = target.title,
            year = target.year,
            posterPath = target.posterPath,
            backdropPath = backdropPath,
            imdbId = target.imdbId,
            season = target.season,
            episode = target.episode,
            episodeTitle = target.episodeTitle,
            streamURLString = streamURL,
            streamTitle = streamTitle,
            positionSeconds = positionSeconds,
            durationSeconds = durationSeconds,
            updatedAtMillis = System.currentTimeMillis()
        )
        val updated = listOf(item) + _continueWatching.value.filterNot { it.id == mediaKey }
        val trimmed = updated.take(20)
        _continueWatching.value = trimmed
        persistContinueWatching(trimmed)
        watchNextManager?.syncWatchNext(item)
    }

    fun savedProgress(tmdbId: Int, mediaType: MediaType, season: Int?, episode: Int?): PlaybackProgressItem? {
        val mediaKey = "${mediaType.rawValue}:$tmdbId"
        val item = _continueWatching.value.firstOrNull { it.id == mediaKey } ?: return null
        return if (mediaType == MediaType.TV) {
            if (item.season == season && item.episode == episode) item else null
        } else {
            item
        }
    }

    fun removeContinueWatching(id: String) {
        val next = _continueWatching.value.filterNot { it.id == id }
        _continueWatching.value = next
        persistContinueWatching(next)
        watchNextManager?.removeWatchNext(id)
    }

    // MARK: - Library Entries

    fun keyFor(item: MediaItem): String {
        val type = if (item.resolvedMediaType == MediaType.TV) "tv" else "movie"
        return "$type:${item.id}"
    }

    fun entryFor(item: MediaItem): LibraryEntry? = _entries.value[keyFor(item)]

    private fun ensureEntry(item: MediaItem): LibraryEntry {
        val k = keyFor(item)
        _entries.value[k]?.let { return it }
        val type = if (item.resolvedMediaType == MediaType.TV) "tv" else "movie"
        val now = System.currentTimeMillis()
        return LibraryEntry(
            mediaId = item.id,
            mediaType = type,
            title = item.displayTitle,
            posterPath = item.posterPath,
            voteAverage = item.voteAverage,
            year = item.year,
            savedAtMillis = now,
            updatedAtMillis = now
        )
    }

    private fun commitOrPrune(entry: LibraryEntry) {
        val next = _entries.value.toMutableMap()
        if (!entry.isWatchlist && !entry.isFavorite && !entry.isWatched &&
            entry.personalRating == null && entry.note.trim().isEmpty()
        ) {
            next.remove(entry.id)
        } else {
            next[entry.id] = entry
        }
        _entries.value = next
        persistEntries(next)
    }

    fun toggleWatchlist(item: MediaItem) {
        val current = ensureEntry(item)
        commitOrPrune(current.copy(isWatchlist = !current.isWatchlist, updatedAtMillis = System.currentTimeMillis()))
    }

    fun toggleFavorite(item: MediaItem) {
        val current = ensureEntry(item)
        commitOrPrune(current.copy(isFavorite = !current.isFavorite, updatedAtMillis = System.currentTimeMillis()))
    }

    fun toggleWatched(item: MediaItem) {
        val current = ensureEntry(item)
        commitOrPrune(current.copy(isWatched = !current.isWatched, updatedAtMillis = System.currentTimeMillis()))
    }

    fun setWatchedDetails(item: MediaItem, watched: Boolean, rating: Int?, note: String) {
        val current = ensureEntry(item)
        val validRating = rating?.takeIf { it in 1..10 }
        commitOrPrune(
            current.copy(
                isWatched = watched,
                personalRating = validRating,
                note = note.take(500),
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    fun filteredEntries(tab: LibraryTabKind, sort: LibrarySortMode): List<LibraryEntry> {
        val base = when (tab) {
            LibraryTabKind.WATCHLIST -> _entries.value.values.filter { it.isWatchlist }
            LibraryTabKind.FAVORITES -> _entries.value.values.filter { it.isFavorite }
            LibraryTabKind.WATCHED -> _entries.value.values.filter { it.isWatched }
            LibraryTabKind.RECENT, LibraryTabKind.DOWNLOADS -> return emptyList()
        }
        return when (sort) {
            LibrarySortMode.RECENT -> base.sortedByDescending { it.updatedAtMillis }
            LibrarySortMode.RATING -> base.sortedByDescending { it.voteAverage ?: 0.0 }
            LibrarySortMode.YEAR -> base.sortedByDescending { it.year }
        }
    }

    fun clearTab(tab: LibraryTabKind) {
        when (tab) {
            LibraryTabKind.RECENT -> {
                _recentHistory.value = emptyList()
                persistRecent(emptyList())
            }
            LibraryTabKind.DOWNLOADS -> Unit
            LibraryTabKind.WATCHLIST, LibraryTabKind.FAVORITES, LibraryTabKind.WATCHED -> {
                val next = _entries.value.toMutableMap()
                var changed = false
                for (k in next.keys.toList()) {
                    val entry = next[k] ?: continue
                    val updated = when (tab) {
                        LibraryTabKind.WATCHLIST -> if (entry.isWatchlist) entry.copy(isWatchlist = false) else entry
                        LibraryTabKind.FAVORITES -> if (entry.isFavorite) entry.copy(isFavorite = false) else entry
                        LibraryTabKind.WATCHED -> if (entry.isWatched) entry.copy(isWatched = false) else entry
                        else -> entry
                    }
                    if (updated === entry) continue
                    changed = true
                    if (!updated.isWatchlist && !updated.isFavorite && !updated.isWatched &&
                        updated.personalRating == null && updated.note.trim().isEmpty()
                    ) {
                        next.remove(k)
                    } else {
                        next[k] = updated
                    }
                }
                if (changed) {
                    _entries.value = next
                    persistEntries(next)
                }
            }
        }
    }

    // MARK: - Recently Viewed

    fun recordViewed(item: MediaItem) {
        if (item.resolvedMediaType == MediaType.PERSON) return
        val type = if (item.resolvedMediaType == MediaType.TV) "tv" else "movie"
        val idKey = "$type:${item.id}"
        val recent = RecentHistoryItem(
            mediaId = item.id,
            mediaType = type,
            title = item.displayTitle,
            posterPath = item.posterPath,
            voteAverage = item.voteAverage,
            year = item.year,
            viewedAtMillis = System.currentTimeMillis()
        )
        val next = (listOf(recent) + _recentHistory.value.filterNot { it.id == idKey }).take(20)
        _recentHistory.value = next
        persistRecent(next)
    }

    // MARK: - Recent Searches

    fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val next = (listOf(trimmed) + _recentSearches.value.filterNot { it.equals(trimmed, ignoreCase = true) }).take(8)
        _recentSearches.value = next
        persistSearches(next)
    }

    fun clearRecentSearches() {
        _recentSearches.value = emptyList()
        persistSearches(emptyList())
    }

    // MARK: - Stremio Addons

    fun installAddon(manifestUrl: String, baseUrl: String, manifest: StremioManifest) {
        val key = "${manifest.id}::$baseUrl"
        val addon = InstalledAddon(
            installKey = key,
            manifestUrl = manifestUrl,
            baseUrl = baseUrl,
            enabled = true,
            installedAtMillis = System.currentTimeMillis(),
            manifest = manifest
        )
        val next = listOf(addon) + _addons.value.filterNot { it.installKey == key }
        _addons.value = next
        persistAddons(next)
    }

    fun toggleAddon(installKey: String) {
        val next = _addons.value.map {
            if (it.installKey == installKey) it.copy(enabled = !it.enabled) else it
        }
        _addons.value = next
        persistAddons(next)
    }

    fun removeAddon(installKey: String) {
        val next = _addons.value.filterNot { it.installKey == installKey }
        _addons.value = next
        persistAddons(next)
    }
}
