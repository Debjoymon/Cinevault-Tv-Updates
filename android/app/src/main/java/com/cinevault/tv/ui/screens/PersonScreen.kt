package com.cinevault.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.MediaType
import com.cinevault.tv.model.PersonDetail
import com.cinevault.tv.ui.components.CineTVButton
import com.cinevault.tv.ui.components.CineTVIconButton
import com.cinevault.tv.ui.components.MoviePosterCardTV
import com.cinevault.tv.ui.theme.AppLayoutMode
import com.cinevault.tv.ui.theme.CineAccentRed
import com.cinevault.tv.ui.theme.CineBorder
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.CineTextSecondary
import com.cinevault.tv.ui.theme.LocalAppLayoutMode

@Composable
fun PersonScreen(
    personId: Int,
    onBack: () -> Unit,
    onOpenDetail: (MediaItem) -> Unit
) {
    val context = LocalContext.current
    val app = CineVaultApplication.instance
    val tmdb = app.tmdbService
    val store = app.libraryStore
    val entries by store.entries.collectAsState()
    val continueWatching by store.continueWatching.collectAsState()
    val progressById = remember(continueWatching) { continueWatching.associateBy { it.tmdbId } }

    var person by remember { mutableStateOf<PersonDetail?>(null) }
    var credits by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(personId, reloadNonce) {
        isLoading = true
        errorMessage = null
        try {
            val bundle = tmdb.fetchPersonDetail(personId)
            person = bundle.person
            credits = bundle.credits
        } catch (e: Exception) {
            errorMessage = e.localizedMessage ?: "Failed to load profile."
        }
        isLoading = false
    }

    val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE
    val hPad = if (isMobile) 16.dp else 42.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CineObsidian)
            .padding(horizontal = hPad, vertical = if (isMobile) 18.dp else 28.dp)
    ) {
        when {
            isLoading -> {
                CircularProgressIndicator(color = CineAccentRed, modifier = Modifier.align(Alignment.Center))
            }
            errorMessage != null -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = CineAccentRed, modifier = Modifier.size(44.dp))
                    Text("Failed to Load Profile", color = CineTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(errorMessage.orEmpty(), color = CineTextSecondary, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CineTVButton(text = "Back", onClick = onBack)
                        CineTVButton(text = "Retry", isPrimary = true, onClick = { reloadNonce++ })
                    }
                }
            }
            person != null -> {
                val p = person!!
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = if (isMobile) 108.dp else 144.dp),
                    contentPadding = PaddingValues(bottom = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (isMobile) 12.dp else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isMobile) 14.dp else 18.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(
                        key = "person_header",
                        contentType = "person_header",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            CineTVIconButton(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                size = if (isMobile) 40.dp else 46.dp,
                                onClick = onBack
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (isMobile) 14.dp else 22.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(if (isMobile) 80.dp else 104.dp)
                                        .clip(CircleShape)
                                        .background(CineCard)
                                        .border(1.5.dp, CineBorder, CircleShape)
                                ) {
                                    val photoRequest = remember(p.photoURL) {
                                        p.photoURL?.let { url ->
                                            ImageRequest.Builder(context)
                                                .data(url)
                                                .crossfade(true)
                                                .memoryCachePolicy(CachePolicy.ENABLED)
                                                .diskCachePolicy(CachePolicy.ENABLED)
                                                .size(240, 240)
                                                .build()
                                        }
                                    }
                                    if (photoRequest != null) {
                                        Image(
                                            painter = rememberAsyncImagePainter(model = photoRequest),
                                            contentDescription = p.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(Icons.Default.Person, contentDescription = null, tint = CineTextSecondary, modifier = Modifier.size(if (isMobile) 34.dp else 44.dp))
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = p.name,
                                        color = CineTextPrimary,
                                        fontSize = if (isMobile) 22.sp else 28.sp,
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (!p.knownForDepartment.isNullOrBlank()) {
                                        Text(p.knownForDepartment, color = CineAccentRed, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    }
                                    if (!p.placeOfBirth.isNullOrBlank()) {
                                        Text(p.placeOfBirth, color = CineTextSecondary, fontSize = 13.sp)
                                    }
                                }
                            }

                            if (!p.biography.isNullOrBlank()) {
                                Text(
                                    text = p.biography,
                                    color = CineTextSecondary,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    maxLines = 5
                                )
                            }

                            if (credits.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Known For", color = CineTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    items(
                        items = credits,
                        key = { "${it.mediaType ?: "m"}-${it.id}" },
                        contentType = { "person_credit" }
                    ) { item ->
                        val typeKey = if (item.resolvedMediaType == MediaType.TV) "tv" else "movie"
                        MoviePosterCardTV(
                            item = item,
                            cardKey = "person_${personId}_${typeKey}_${item.id}",
                            libraryEntry = entries["$typeKey:${item.id}"],
                            progressItem = progressById[item.id],
                            onClick = { onOpenDetail(item) }
                        )
                    }
                }
            }
        }
    }
}
