package com.cinevault.tv.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Scale
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.data.LibrarySortMode
import com.cinevault.tv.data.LibraryTabKind
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.MediaType
import com.cinevault.tv.model.OfflineDownloadItem
import com.cinevault.tv.model.OfflineDownloadState
import com.cinevault.tv.model.WatchTarget
import com.cinevault.tv.ui.components.CineChip
import com.cinevault.tv.ui.components.CineTVButton
import com.cinevault.tv.ui.components.CineTVIconButton
import com.cinevault.tv.ui.components.MoviePosterCardTV
import com.cinevault.tv.ui.components.PosterFallbackBox
import com.cinevault.tv.ui.player.ExoPlayerScreen
import com.cinevault.tv.ui.theme.AppLayoutMode
import com.cinevault.tv.ui.theme.CineAccentRed
import com.cinevault.tv.ui.theme.CineBorder
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.CineTextSecondary
import com.cinevault.tv.ui.theme.LocalAppLayoutMode
import com.cinevault.tv.viewmodel.LibraryViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    onOpenDetail: (MediaItem) -> Unit,
    libraryViewModel: LibraryViewModel = viewModel()
) {
    val context = LocalContext.current
    val app = CineVaultApplication.instance
    val store = app.libraryStore
    val downloadManager = app.downloadManager

    val uiState by libraryViewModel.uiState.collectAsState()
    val downloads by downloadManager.downloads.collectAsState()
    val selectedTab = uiState.selectedTab
    val sortMode = uiState.sortMode

    var showClearDialog by remember { mutableStateOf(false) }
    var offlinePlayItem by remember { mutableStateOf<OfflineDownloadItem?>(null) }
    var offlineError by remember { mutableStateOf<String?>(null) }

    if (offlinePlayItem != null) {
        val dl = offlinePlayItem!!
        val dlMediaType = if (dl.mediaType == "tv") MediaType.TV else MediaType.MOVIE
        val savedResume = if (dl.tmdbId > 0) {
            store.savedProgress(dl.tmdbId, dlMediaType, null, null)?.positionSeconds
        } else null
        ExoPlayerScreen(
            streamUrl = dl.localUriString ?: dl.sourceURLString,
            title = dl.title,
            subtitle = dl.subtitle ?: "Offline Media3 Cache",
            resumeTimeSeconds = savedResume,
            nextEpisodeLabel = null,
            externalSubtitles = emptyList(),
            onSaveProgress = { pos, dur ->
                if (dl.tmdbId > 0) {
                    store.savePlaybackProgress(
                        target = WatchTarget(
                            tmdbId = dl.tmdbId,
                            mediaType = dlMediaType,
                            title = dl.title,
                            year = "",
                            posterPath = dl.posterPath
                        ),
                        streamURL = dl.localUriString ?: dl.sourceURLString,
                        streamTitle = "Offline Cache",
                        positionSeconds = pos,
                        durationSeconds = dur
                    )
                }
            },
            onPlayNextEpisode = null,
            onCloseWithError = { err ->
                if (!err.isNullOrBlank()) offlineError = err
                offlinePlayItem = null
            }
        )
        return
    }

    val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE
    val hPad = if (isMobile) 16.dp else 48.dp

    Column(
        verticalArrangement = Arrangement.spacedBy(if (isMobile) 12.dp else 16.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(CineObsidian)
            .padding(
                start = hPad,
                end = hPad,
                top = if (isMobile) 18.dp else 12.dp,
                bottom = if (isMobile) 18.dp else 27.dp
            )
    ) {
        Text(
            text = "Library",
            color = CineTextPrimary,
            fontSize = if (isMobile) 22.sp else 28.sp,
            fontWeight = FontWeight.Bold
        )

        // Library Tab Switcher
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(LibraryTabKind.entries, key = { it.name }, contentType = { "tab_chip" }) { tab ->
                CineChip(
                    text = tab.label,
                    isSelected = selectedTab == tab,
                    onClick = { libraryViewModel.selectTab(tab) }
                )
            }
        }

        when (selectedTab) {
            LibraryTabKind.DOWNLOADS -> {
                if (downloads.isEmpty()) {
                    LibraryEmptyTV(
                        title = "No Offline Downloads Yet",
                        subtitle = "Press the Download button next to any stream in Watch to cache it via Media3 for offline TV playback."
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("${downloads.size} cached media item(s)", color = CineTextSecondary, fontSize = 14.sp)
                        CineTVButton(text = "Clear Downloads", onClick = { showClearDialog = true })
                    }

                    offlineError?.let {
                        Text(it, color = Color(0xFFFF9800), fontSize = 13.sp)
                    }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(downloads, key = { it.id }, contentType = { "download_card" }) { dl ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (isMobile) 12.dp else 16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CineCard)
                                    .border(1.dp, CineBorder, RoundedCornerShape(8.dp))
                                    .padding(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(64.dp)
                                        .height(94.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                ) {
                                    val posterRequest = remember(dl.cardPosterURL) {
                                        dl.cardPosterURL?.let { url ->
                                            ImageRequest.Builder(context)
                                                .data(url)
                                                .crossfade(true)
                                                .memoryCachePolicy(CachePolicy.ENABLED)
                                                .diskCachePolicy(CachePolicy.ENABLED)
                                                .size(160, 240)
                                                .scale(Scale.FILL)
                                                .build()
                                        }
                                    }
                                    if (posterRequest != null) {
                                        val painter = rememberAsyncImagePainter(model = posterRequest)
                                        if (painter.state is AsyncImagePainter.State.Error) {
                                            PosterFallbackBox(title = dl.title)
                                        } else {
                                            Image(
                                                painter = painter,
                                                contentDescription = dl.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(CineCard)
                                            )
                                        }
                                    } else {
                                        PosterFallbackBox(title = dl.title)
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dl.title,
                                        color = CineTextPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    dl.subtitle?.takeIf { it.isNotBlank() }?.let {
                                        Text(it, color = CineTextSecondary, fontSize = 13.sp)
                                    }
                                    when (dl.state) {
                                        OfflineDownloadState.DOWNLOADING -> {
                                            LinearProgressIndicator(
                                                progress = { dl.progress.toFloat().coerceIn(0f, 1f) },
                                                color = CineAccentRed,
                                                trackColor = CineObsidian,
                                                modifier = Modifier.fillMaxWidth(0.75f)
                                            )
                                            Text("Caching Media3 · ${(dl.progress * 100).toInt()}%", color = CineTextSecondary, fontSize = 12.sp)
                                        }
                                        OfflineDownloadState.COMPLETED -> {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF4CAF50), modifier = Modifier.size(16.dp))
                                                Text("Ready Offline", color = Color(0xFF4CAF50), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        OfflineDownloadState.FAILED -> {
                                            Text(dl.errorMessage ?: "Download failed", color = Color(0xFFFF9800), fontSize = 12.sp)
                                        }
                                    }

                                    if (isMobile) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(top = 4.dp)
                                        ) {
                                            if (dl.state == OfflineDownloadState.COMPLETED) {
                                                CineTVButton(
                                                    text = "Play Offline",
                                                    icon = Icons.Default.PlayArrow,
                                                    isPrimary = true,
                                                    onClick = {
                                                        offlineError = null
                                                        offlinePlayItem = dl
                                                    }
                                                )
                                            }
                                            CineTVIconButton(
                                                icon = Icons.Default.Delete,
                                                contentDescription = "Delete download",
                                                size = 40.dp,
                                                onClick = { downloadManager.cancelOrDelete(dl.id) }
                                            )
                                        }
                                    }
                                }

                                if (!isMobile) {
                                    if (dl.state == OfflineDownloadState.COMPLETED) {
                                        CineTVButton(
                                            text = "Play Offline",
                                            icon = Icons.Default.PlayArrow,
                                            isPrimary = true,
                                            onClick = {
                                                offlineError = null
                                                offlinePlayItem = dl
                                            }
                                        )
                                    }

                                    CineTVIconButton(
                                        icon = Icons.Default.Delete,
                                        contentDescription = "Delete download",
                                        onClick = { downloadManager.cancelOrDelete(dl.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            LibraryTabKind.RECENT -> {
                if (uiState.recentCards.isEmpty()) {
                    LibraryEmptyTV(
                        title = "No Recently Viewed Titles",
                        subtitle = "Movies and TV shows you inspect appear here for quick resuming."
                    )
                } else {
                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CineTVButton(text = "Clear History", onClick = { showClearDialog = true })
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = if (isMobile) 108.dp else 144.dp),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (isMobile) 12.dp else 16.dp),
                        verticalArrangement = Arrangement.spacedBy(if (isMobile) 14.dp else 18.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(uiState.recentCards, key = { it.id }, contentType = { "recent_card" }) { card ->
                            MoviePosterCardTV(
                                item = card.mediaItem,
                                cardKey = "lib_recent_${card.id}",
                                libraryEntry = card.libraryEntry,
                                progressItem = card.progressItem,
                                onClick = { onOpenDetail(card.mediaItem) }
                            )
                        }
                    }
                }
            }

            else -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(LibrarySortMode.entries, key = { it.name }, contentType = { "sort_chip" }) { mode ->
                            CineChip(
                                text = mode.label,
                                isSelected = sortMode == mode,
                                onClick = { libraryViewModel.selectSortMode(mode) }
                            )
                        }
                    }
                    if (uiState.filteredCards.isNotEmpty()) {
                        CineTVButton(text = if (isMobile) "Clear" else "Clear ${selectedTab.label}", onClick = { showClearDialog = true })
                    }
                }

                if (uiState.filteredCards.isEmpty()) {
                    LibraryEmptyTV(
                        title = "No ${selectedTab.label} Titles Yet",
                        subtitle = "Select ${selectedTab.label} on any movie or TV series to save it here on your device."
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = if (isMobile) 108.dp else 144.dp),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (isMobile) 12.dp else 16.dp),
                        verticalArrangement = Arrangement.spacedBy(if (isMobile) 14.dp else 18.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(uiState.filteredCards, key = { it.id }, contentType = { "library_card" }) { card ->
                            MoviePosterCardTV(
                                item = card.mediaItem,
                                cardKey = "lib_${selectedTab.name}_${card.id}",
                                libraryEntry = card.libraryEntry,
                                progressItem = card.progressItem,
                                personalRating = card.personalRating,
                                onClick = { onOpenDetail(card.mediaItem) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = CineCard,
            titleContentColor = CineTextPrimary,
            textContentColor = CineTextSecondary,
            title = { Text("Clear ${selectedTab.label}?") },
            text = { Text("This removes all items from your ${selectedTab.label} tab on this device.") },
            confirmButton = {
                TextButton(onClick = {
                    if (selectedTab == LibraryTabKind.DOWNLOADS) {
                        downloadManager.clearAll()
                    } else {
                        store.clearTab(selectedTab)
                    }
                    showClearDialog = false
                }) {
                    Text("Clear", color = CineAccentRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = Color.White)
                }
            }
        )
    }
}

@Composable
private fun LibraryEmptyTV(title: String, subtitle: String) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .widthIn(max = 480.dp)
                .padding(horizontal = 16.dp)
        ) {
            Icon(Icons.Default.Bookmark, contentDescription = null, tint = CineAccentRed, modifier = Modifier.size(52.dp))
            Text(title, color = CineTextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(subtitle, color = CineTextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }
}
