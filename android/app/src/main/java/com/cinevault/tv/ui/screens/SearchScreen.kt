package com.cinevault.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.MediaType
import com.cinevault.tv.ui.components.CineChip
import com.cinevault.tv.ui.components.CineTVButton
import com.cinevault.tv.ui.components.CineTVIconButton
import com.cinevault.tv.ui.components.MoviePosterCardTV
import com.cinevault.tv.ui.components.tvFocusHighlight
import com.cinevault.tv.ui.theme.AppLayoutMode
import com.cinevault.tv.ui.theme.CineAccentRed
import com.cinevault.tv.ui.theme.CineBorder
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.CineTextSecondary
import com.cinevault.tv.ui.theme.LocalAppLayoutMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val movieGenres = listOf(
    "28" to "Action",
    "878" to "Sci-Fi",
    "16" to "Animation",
    "53" to "Thriller",
    "35" to "Comedy",
    "18" to "Drama",
    "27" to "Horror"
)

private val tvGenres = listOf(
    "10759" to "Action & Adv",
    "10765" to "Sci-Fi & Fantasy",
    "16" to "Animation",
    "80" to "Crime",
    "35" to "Comedy",
    "18" to "Drama"
)

@Composable
fun SearchScreen(
    onOpenDetail: (MediaItem) -> Unit,
    onOpenPerson: (Int) -> Unit
) {
    val app = CineVaultApplication.instance
    val tmdb = app.tmdbService
    val store = app.libraryStore
    val scope = rememberCoroutineScope()

    val entries by store.entries.collectAsState()
    val continueWatching by store.continueWatching.collectAsState()
    val progressById = remember(continueWatching) { continueWatching.associateBy { it.tmdbId } }
    val recentSearches by store.recentSearches.collectAsState()
    val searchCategories = remember {
        listOf(
            "all" to "All",
            "movie" to "Movies",
            "tv" to "Series",
            "person" to "People"
        )
    }

    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("all") }
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(query, category, selectedGenre) {
        val trimmed = query.trim()
        if (trimmed.isEmpty() && category != "movie" && category != "tv") {
            results = emptyList()
            searchError = null
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        searchError = null
        if (trimmed.isNotEmpty()) {
            delay(280L)
        }
        try {
            results = tmdb.search(trimmed, category, selectedGenre)
        } catch (e: Exception) {
            results = emptyList()
            searchError = e.localizedMessage ?: "Search failed."
        }
        isSearching = false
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
            text = "Search",
            color = CineTextPrimary,
            fontSize = if (isMobile) 22.sp else 28.sp,
            fontWeight = FontWeight.Bold
        )

        // Search Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            var searchFocused by remember { mutableStateOf(false) }
            val searchShape = RoundedCornerShape(14.dp)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search movies, TV shows, cast...", color = CineTextSecondary) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CineAccentRed) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        val trimmed = query.trim()
                        if (trimmed.isNotEmpty()) {
                            store.addRecentSearch(trimmed)
                            scope.launch {
                                isSearching = true
                                searchError = null
                                try {
                                    results = tmdb.search(trimmed, category, selectedGenre)
                                } catch (e: Exception) {
                                    results = emptyList()
                                    searchError = e.localizedMessage ?: "Search failed."
                                }
                                isSearching = false
                            }
                        }
                    }
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CineCard,
                    unfocusedContainerColor = CineCard,
                    focusedTextColor = CineTextPrimary,
                    unfocusedTextColor = CineTextPrimary,
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = CineBorder,
                    cursorColor = CineAccentRed
                ),
                shape = searchShape,
                modifier = Modifier
                    .weight(1f)
                    .tvFocusHighlight(
                        isFocused = searchFocused,
                        shape = searchShape,
                        glowColor = Color.White,
                        focusedScale = 1.015f,
                        focusedElevation = 14.dp,
                        restingElevation = 0.dp,
                        cornerRadius = 14.dp,
                        pulseGlow = false
                    )
                    .onFocusChanged { searchFocused = it.isFocused }
            )

            if (query.isNotEmpty()) {
                CineTVIconButton(
                    icon = Icons.Default.Clear,
                    contentDescription = "Clear search",
                    onClick = {
                        query = ""
                        results = emptyList()
                    }
                )
            }
        }

        // Category Filter Pills
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(
                items = searchCategories,
                key = { it.first },
                contentType = { "category_pill" }
            ) { (id, label) ->
                CineChip(
                    text = label,
                    isSelected = category == id,
                    onClick = {
                        category = id
                        selectedGenre = null
                    }
                )
            }
        }

        // Genre Chips when browsing Movies / Series without a text query
        if (query.trim().isEmpty() && (category == "movie" || category == "tv")) {
            val list = if (category == "movie") movieGenres else tvGenres
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item(key = "popular_genre", contentType = "genre_pill") {
                    CineChip(
                        text = "Popular",
                        isSelected = selectedGenre == null,
                        onClick = { selectedGenre = null }
                    )
                }
                items(list, key = { it.first }, contentType = { "genre_pill" }) { (id, label) ->
                    CineChip(
                        text = label,
                        isSelected = selectedGenre == id,
                        onClick = { selectedGenre = id }
                    )
                }
            }
        }

        // Recent Searches
        if (query.isEmpty() && results.isEmpty() && recentSearches.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Recent Searches", color = CineTextSecondary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    CineTVButton(text = "Clear", onClick = { store.clearRecentSearches() })
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(recentSearches, key = { it }, contentType = { "recent_search_pill" }) { recent ->
                        CineChip(
                            text = recent,
                            isSelected = false,
                            onClick = { query = recent }
                        )
                    }
                }
            }
        }

        when {
            isSearching -> {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    CircularProgressIndicator(color = CineAccentRed)
                }
            }
            searchError != null -> {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = CineAccentRed, modifier = Modifier.size(42.dp))
                        Text(searchError.orEmpty(), color = CineTextSecondary, fontSize = 16.sp)
                    }
                }
            }
            results.isEmpty() && query.isNotEmpty() -> {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = CineTextSecondary, modifier = Modifier.size(42.dp))
                        Text("No titles matching \"$query\"", color = CineTextSecondary, fontSize = 16.sp)
                    }
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = if (isMobile) 108.dp else 144.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (isMobile) 12.dp else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isMobile) 14.dp else 18.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = results,
                        key = { "${it.mediaType ?: "m"}-${it.id}" },
                        contentType = { "search_result_${it.mediaType ?: "item"}" }
                    ) { item ->
                        if (item.resolvedMediaType == MediaType.PERSON) {
                            MoviePosterCardTV(
                                item = item,
                                cardKey = "search_person_${item.id}",
                                showRatingBadge = false,
                                onClick = { onOpenPerson(item.id) }
                            )
                        } else {
                            val typeKey = if (item.resolvedMediaType == MediaType.TV) "tv" else "movie"
                            MoviePosterCardTV(
                                item = item,
                                cardKey = "search_${typeKey}_${item.id}",
                                libraryEntry = entries["$typeKey:${item.id}"],
                                progressItem = progressById[item.id],
                                onClick = {
                                    if (query.trim().isNotEmpty()) {
                                        store.addRecentSearch(query.trim())
                                    }
                                    onOpenDetail(item)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
