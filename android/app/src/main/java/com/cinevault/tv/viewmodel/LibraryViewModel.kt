package com.cinevault.tv.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.data.LibrarySortMode
import com.cinevault.tv.data.LibraryTabKind
import com.cinevault.tv.model.LibraryEntry
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.PlaybackProgressItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

@Immutable
data class LibraryCardUiModel(
    val id: String,
    val mediaItem: MediaItem,
    val libraryEntry: LibraryEntry?,
    val progressItem: PlaybackProgressItem?,
    val personalRating: Int?
)

@Immutable
data class LibraryUiState(
    val selectedTab: LibraryTabKind = LibraryTabKind.WATCHLIST,
    val sortMode: LibrarySortMode = LibrarySortMode.RECENT,
    val recentCards: List<LibraryCardUiModel> = emptyList(),
    val filteredCards: List<LibraryCardUiModel> = emptyList()
)

class LibraryViewModel : ViewModel() {
    private val app = CineVaultApplication.instance
    private val store = app.libraryStore

    private val _selectedTab = MutableStateFlow(LibraryTabKind.WATCHLIST)
    private val _sortMode = MutableStateFlow(LibrarySortMode.RECENT)

    val uiState: StateFlow<LibraryUiState> = combine(
        _selectedTab,
        _sortMode,
        store.entries,
        store.recentHistory,
        store.continueWatching
    ) { tab, sort, entries, recentHistory, continueWatching ->
        val progressByTmdb = continueWatching.associateBy { it.tmdbId }

        val recentCards = if (tab == LibraryTabKind.RECENT) {
            recentHistory.map { recent ->
                val media = recent.toMediaItem()
                LibraryCardUiModel(
                    id = recent.id,
                    mediaItem = media,
                    libraryEntry = entries[store.keyFor(media)],
                    progressItem = progressByTmdb[media.id],
                    personalRating = null
                )
            }
        } else {
            emptyList()
        }

        val filteredCards = if (tab != LibraryTabKind.RECENT && tab != LibraryTabKind.DOWNLOADS) {
            val base = when (tab) {
                LibraryTabKind.WATCHLIST -> entries.values.filter { it.isWatchlist }
                LibraryTabKind.FAVORITES -> entries.values.filter { it.isFavorite }
                LibraryTabKind.WATCHED -> entries.values.filter { it.isWatched }
                LibraryTabKind.RECENT, LibraryTabKind.DOWNLOADS -> emptyList()
            }
            val sorted = when (sort) {
                LibrarySortMode.RECENT -> base.sortedByDescending { it.updatedAtMillis }
                LibrarySortMode.RATING -> base.sortedByDescending { it.voteAverage ?: 0.0 }
                LibrarySortMode.YEAR -> base.sortedByDescending { it.year }
            }
            sorted.map { entry ->
                val media = entry.toMediaItem()
                LibraryCardUiModel(
                    id = entry.id,
                    mediaItem = media,
                    libraryEntry = entry,
                    progressItem = progressByTmdb[media.id],
                    personalRating = entry.personalRating
                )
            }
        } else {
            emptyList()
        }

        LibraryUiState(
            selectedTab = tab,
            sortMode = sort,
            recentCards = recentCards,
            filteredCards = filteredCards
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = LibraryUiState()
        )

    fun selectTab(tab: LibraryTabKind) {
        _selectedTab.value = tab
    }

    fun selectSortMode(mode: LibrarySortMode) {
        _sortMode.value = mode
    }
}
