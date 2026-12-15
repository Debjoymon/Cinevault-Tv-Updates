package com.cinevault.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.MediaType
import com.cinevault.tv.ui.components.CineTVIconButton
import com.cinevault.tv.ui.components.MoviePosterCardTV
import com.cinevault.tv.ui.theme.AppLayoutMode
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.LocalAppLayoutMode

@Composable
fun SeeAllScreen(
    title: String,
    items: List<MediaItem>,
    onBack: () -> Unit,
    onOpenDetail: (MediaItem) -> Unit
) {
    val store = CineVaultApplication.instance.libraryStore
    val entries by store.entries.collectAsState()
    val continueWatching by store.continueWatching.collectAsState()
    val progressById = remember(continueWatching) { continueWatching.associateBy { it.tmdbId } }
    val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE
    val hPad = if (isMobile) 16.dp else 42.dp

    Column(
        verticalArrangement = Arrangement.spacedBy(if (isMobile) 14.dp else 18.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(CineObsidian)
            .padding(horizontal = hPad, vertical = if (isMobile) 18.dp else 28.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isMobile) 12.dp else 16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            CineTVIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                size = if (isMobile) 40.dp else 46.dp,
                onClick = onBack
            )
            Text(
                text = title,
                color = CineTextPrimary,
                fontSize = if (isMobile) 20.sp else 26.sp,
                fontWeight = FontWeight.Bold
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = if (isMobile) 108.dp else 144.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(if (isMobile) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (isMobile) 14.dp else 18.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(
                items = items,
                key = { "${it.mediaType ?: "m"}-${it.id}" },
                contentType = { "poster_grid_item" }
            ) { item ->
                val typeKey = if (item.resolvedMediaType == MediaType.TV) "tv" else "movie"
                MoviePosterCardTV(
                    item = item,
                    cardKey = "seeall_${title}_${typeKey}_${item.id}",
                    libraryEntry = entries["$typeKey:${item.id}"],
                    progressItem = progressById[item.id],
                    onClick = { onOpenDetail(item) }
                )
            }
        }
    }
}
