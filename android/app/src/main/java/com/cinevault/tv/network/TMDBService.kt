package com.cinevault.tv.network

import android.content.Context
import android.util.LruCache
import androidx.compose.runtime.Immutable
import com.cinevault.tv.model.CastMember
import com.cinevault.tv.model.EpisodeItem
import com.cinevault.tv.model.ExternalIDs
import com.cinevault.tv.model.Genre
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.MediaType
import com.cinevault.tv.model.MovieDetail
import com.cinevault.tv.model.PersonDetail
import com.cinevault.tv.model.SeasonInfo
import com.cinevault.tv.model.ShowDetail
import com.cinevault.tv.model.VideoItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.CacheControl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@Immutable
@Serializable
data class HomeFeed(
    val hero: MovieDetail? = null,
    val heroes: List<MovieDetail> = emptyList(),
    val trending: List<MediaItem> = emptyList(),
    val popularMovies: List<MediaItem> = emptyList(),
    val popularTV: List<MediaItem> = emptyList(),
    val nowPlaying: List<MediaItem> = emptyList(),
    val topRated: List<MediaItem> = emptyList(),
    val topTV: List<MediaItem> = emptyList(),
    val actionMovies: List<MediaItem> = emptyList(),
    val sciFiMovies: List<MediaItem> = emptyList(),
    val animationMovies: List<MediaItem> = emptyList(),
    val thrillerMovies: List<MediaItem> = emptyList(),
    val comedyMovies: List<MediaItem> = emptyList(),
    val horrorMovies: List<MediaItem> = emptyList(),
    val trendingTV: List<MediaItem> = emptyList(),
    val dramaTV: List<MediaItem> = emptyList(),
    val comedyTV: List<MediaItem> = emptyList(),
    val sciFiTV: List<MediaItem> = emptyList(),
    val crimeTV: List<MediaItem> = emptyList(),
    val isFullFeed: Boolean = true
)

@Immutable
data class MovieDetailBundle(
    val detail: MovieDetail,
    val cast: List<CastMember>,
    val trailer: VideoItem?,
    val recommendations: List<MediaItem>,
    val videos: List<VideoItem> = emptyList()
)

@Immutable
data class TVDetailBundle(
    val detail: ShowDetail,
    val cast: List<CastMember>,
    val trailer: VideoItem?,
    val recommendations: List<MediaItem>,
    val videos: List<VideoItem> = emptyList()
)

@Immutable
data class PersonDetailBundle(
    val person: PersonDetail,
    val credits: List<MediaItem>
)

class TMDBService(
    context: Context,
    private val okHttpClientProvider: () -> OkHttpClient = {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .build()
    }
) {
    private val appContext = context.applicationContext
    private val prefs by lazy { appContext.getSharedPreferences("cinevault_prefs", Context.MODE_PRIVATE) }
    private val homeFeedCacheFile = File(appContext.filesDir, "home_feed_cache_v1.json")
    private val keyPref = "user_tmdb_key"

    private val _userApiKey = MutableStateFlow(prefs.getString(keyPref, "") ?: "")
    val userApiKey: StateFlow<String> = _userApiKey.asStateFlow()

    val effectiveKey: String
        get() = _userApiKey.value.trim()

    val hasKey: Boolean
        get() = effectiveKey.isNotEmpty()

    @Volatile
    private var cachedHomeFeedKey: String? = null
    @Volatile
    private var cachedHomeFeed: HomeFeed? = null

    private val movieDetailCache = LruCache<Int, MovieDetailBundle>(60)
    private val tvDetailCache = LruCache<Int, TVDetailBundle>(60)
    private val recommendationsCache = LruCache<String, List<MediaItem>>(60)
    private val runtimeLabelCache = LruCache<String, String>(120)
    private val personDetailCache = LruCache<Int, PersonDetailBundle>(30)
    private val seasonEpisodesCache = LruCache<String, List<EpisodeItem>>(40)
    private val imdbIdCache = LruCache<String, String>(120)
    private val videosCache = LruCache<String, List<VideoItem>>(80)
    private val quickEnrichmentCache = LruCache<String, QuickCardEnrichment>(100)
    private val discoverCache = LruCache<String, List<MediaItem>>(40)

    fun currentCachedHomeFeed(): HomeFeed? =
        if (cachedHomeFeedKey == effectiveKey) cachedHomeFeed else null

    suspend fun loadCachedHomeFeedFromDisk(): HomeFeed? = withContext(Dispatchers.IO) {
        val keySnapshot = effectiveKey
        if (keySnapshot.isEmpty() || !homeFeedCacheFile.exists()) return@withContext null
        runCatching {
            val raw = homeFeedCacheFile.readText()
            val envelope = json.decodeFromString<CachedHomeFeedEnvelope>(raw)
            if (envelope.keyHash != hashApiKey(keySnapshot)) return@withContext null
            cachedHomeFeedKey = keySnapshot
            cachedHomeFeed = envelope.feed
            envelope.feed
        }.getOrNull()
    }

    private suspend fun saveHomeFeedToDisk(keySnapshot: String, feed: HomeFeed) = withContext(Dispatchers.IO) {
        if (keySnapshot.isEmpty()) return@withContext
        runCatching {
            val envelope = CachedHomeFeedEnvelope(
                keyHash = hashApiKey(keySnapshot),
                savedAtMillis = System.currentTimeMillis(),
                feed = feed
            )
            val tmp = File(appContext.filesDir, "home_feed_cache_v1.json.tmp")
            tmp.writeText(json.encodeToString(envelope))
            if (!tmp.renameTo(homeFeedCacheFile)) {
                homeFeedCacheFile.writeText(tmp.readText())
                tmp.delete()
            }
        }
    }

    private fun hashApiKey(key: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
        return digest.joinToString("") { String.format(Locale.US, "%02x", it) }
    }

    fun cachedMovieDetail(id: Int): MovieDetailBundle? = movieDetailCache.get(id)

    fun cachedTVDetail(id: Int): TVDetailBundle? = tvDetailCache.get(id)

    fun cachedRecommendations(id: Int, mediaType: MediaType): List<MediaItem>? {
        val type = if (mediaType == MediaType.TV) "tv" else "movie"
        return recommendationsCache.get("$type:$id")
    }

    fun cachedRuntimeOrSeasons(id: Int, mediaType: MediaType): String? {
        if (mediaType == MediaType.TV) {
            tvDetailCache.get(id)?.detail?.numberOfSeasons?.takeIf { it > 0 }?.let { count ->
                return if (count == 1) "1 Season" else "$count Seasons"
            }
            return runtimeLabelCache.get("tv:$id")?.takeIf { it.isNotEmpty() }
        }
        movieDetailCache.get(id)?.detail?.formattedRuntime?.takeIf { it.isNotEmpty() }?.let { return it }
        cachedHeroDetail(id)?.formattedRuntime?.takeIf { it.isNotEmpty() }?.let { return it }
        return runtimeLabelCache.get("movie:$id")?.takeIf { it.isNotEmpty() }
    }

    fun cachedHeroDetail(id: Int): MovieDetail? =
        currentCachedHomeFeed()?.heroes?.firstOrNull { it.id == id }

    fun setApiKey(key: String) {
        val trimmed = key.trim()
        prefs.edit().putString(keyPref, trimmed).apply()
        cachedHomeFeed = null
        cachedHomeFeedKey = null
        runCatching { homeFeedCacheFile.delete() }
        movieDetailCache.evictAll()
        tvDetailCache.evictAll()
        recommendationsCache.evictAll()
        runtimeLabelCache.evictAll()
        personDetailCache.evictAll()
        seasonEpisodesCache.evictAll()
        imdbIdCache.evictAll()
        videosCache.evictAll()
        quickEnrichmentCache.evictAll()
        discoverCache.evictAll()
        _userApiKey.value = trimmed
    }

    private val baseUrl = "https://api.themoviedb.org/3"

    private val json by lazy {
        Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            isLenient = true
        }
    }

    private val client: OkHttpClient by lazy(okHttpClientProvider)

    @Serializable
    private data class CachedHomeFeedEnvelope(
        val keyHash: String,
        val savedAtMillis: Long,
        val feed: HomeFeed
    )

    @Serializable
    private data class PagedMedia(val results: List<MediaItem> = emptyList())

    @Serializable
    private data class TMDBLogoAsset(
        @SerialName("file_path") val filePath: String,
        @SerialName("iso_639_1") val iso6391: String? = null,
        @SerialName("aspect_ratio") val aspectRatio: Double? = null,
        @SerialName("vote_average") val voteAverage: Double? = null
    )

    @Serializable
    private data class TMDBImagesBlock(
        val logos: List<TMDBLogoAsset>? = null,
        val posters: List<TMDBLogoAsset>? = null
    )

    @Serializable
    private data class TMDBReleaseDateEntry(
        val certification: String? = null,
        val descriptors: List<String>? = null
    )

    @Serializable
    private data class TMDBCountryRelease(
        @SerialName("iso_3166_1") val iso31661: String,
        @SerialName("release_dates") val releaseDates: List<TMDBReleaseDateEntry> = emptyList()
    )

    @Serializable
    private data class TMDBReleaseDatesBlock(val results: List<TMDBCountryRelease>? = null)

    @Serializable
    private data class TMDBContentRatingEntry(
        @SerialName("iso_3166_1") val iso31661: String,
        val rating: String = "",
        val descriptors: List<String>? = null
    )

    @Serializable
    private data class TMDBContentRatingsBlock(val results: List<TMDBContentRatingEntry>? = null)

    @Serializable
    private data class TMDBKeyword(val name: String = "")

    @Serializable
    private data class TMDBKeywordsBlock(
        val keywords: List<TMDBKeyword>? = null,
        val results: List<TMDBKeyword>? = null
    ) {
        val names: List<String>
            get() = (keywords ?: results).orEmpty()
                .map { it.name.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
    }

    @Serializable
    private data class RuntimePayload(
        val runtime: Int? = null,
        @SerialName("number_of_seasons") val numberOfSeasons: Int? = null
    )

    @Serializable
    private data class CreditsBlock(val cast: List<CastMember> = emptyList())

    @Serializable
    private data class VideosBlock(val results: List<VideoItem> = emptyList())

    @Serializable
    private data class MovieAppendPayload(
        val id: Int,
        val title: String,
        val tagline: String? = null,
        val overview: String? = null,
        @SerialName("poster_path") val posterPath: String? = null,
        @SerialName("backdrop_path") val backdropPath: String? = null,
        @SerialName("release_date") val releaseDate: String? = null,
        val runtime: Int? = null,
        @SerialName("vote_average") val voteAverage: Double? = null,
        val genres: List<Genre>? = null,
        val status: String? = null,
        val budget: Long? = null,
        val revenue: Long? = null,
        @SerialName("imdb_id") val imdbId: String? = null,
        @SerialName("external_ids") val externalIds: ExternalIDs? = null,
        val credits: CreditsBlock? = null,
        val videos: VideosBlock? = null,
        val recommendations: PagedMedia? = null,
        val similar: PagedMedia? = null,
        val images: TMDBImagesBlock? = null,
        @SerialName("release_dates") val releaseDates: TMDBReleaseDatesBlock? = null,
        val keywords: TMDBKeywordsBlock? = null
    )

    @Serializable
    private data class TVAppendPayload(
        val id: Int,
        val name: String,
        val tagline: String? = null,
        val overview: String? = null,
        @SerialName("poster_path") val posterPath: String? = null,
        @SerialName("backdrop_path") val backdropPath: String? = null,
        @SerialName("first_air_date") val firstAirDate: String? = null,
        @SerialName("number_of_seasons") val numberOfSeasons: Int? = null,
        @SerialName("number_of_episodes") val numberOfEpisodes: Int? = null,
        @SerialName("vote_average") val voteAverage: Double? = null,
        val genres: List<Genre>? = null,
        val status: String? = null,
        val seasons: List<SeasonInfo>? = null,
        @SerialName("external_ids") val externalIds: ExternalIDs? = null,
        val credits: CreditsBlock? = null,
        val videos: VideosBlock? = null,
        val recommendations: PagedMedia? = null,
        val similar: PagedMedia? = null,
        val images: TMDBImagesBlock? = null,
        @SerialName("content_ratings") val contentRatings: TMDBContentRatingsBlock? = null,
        val keywords: TMDBKeywordsBlock? = null
    )

    @Serializable
    private data class SeasonResponse(val episodes: List<EpisodeItem> = emptyList())

    @Serializable
    private data class CombinedCredits(
        val cast: List<MediaItem>? = null,
        val crew: List<MediaItem>? = null
    )

    @Serializable
    private data class PersonPayload(
        val id: Int,
        val name: String,
        val biography: String? = null,
        val birthday: String? = null,
        val deathday: String? = null,
        @SerialName("place_of_birth") val placeOfBirth: String? = null,
        @SerialName("known_for_department") val knownForDepartment: String? = null,
        @SerialName("profile_path") val profilePath: String? = null,
        @SerialName("combined_credits") val combinedCredits: CombinedCredits? = null
    )

    private suspend fun tmdbGetRaw(
        endpoint: String,
        params: Map<String, String> = emptyMap(),
        bypassHttpCache: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        val key = effectiveKey
        if (key.isEmpty()) {
            throw IOException("TMDB API Key missing. Please add your free TMDB API key in Settings.")
        }

        val isBearer = key.startsWith("ey") || key.length > 40
        val urlBuilder = "$baseUrl$endpoint".toHttpUrl().newBuilder()
        params.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }
        if (!isBearer) {
            urlBuilder.addQueryParameter("api_key", key)
        }

        val reqBuilder = Request.Builder()
            .url(urlBuilder.build())
            .header("Accept", "application/json")
        if (isBearer) {
            reqBuilder.header("Authorization", "Bearer $key")
        }
        if (bypassHttpCache) {
            reqBuilder.cacheControl(CacheControl.FORCE_NETWORK)
        }

        val call = client.newCall(reqBuilder.build())
        val cancelHandle = kotlin.coroutines.coroutineContext[Job]?.invokeOnCompletion { cause ->
            if (cause is CancellationException) {
                runCatching { call.cancel() }
            }
        }
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    if (response.code == 401) {
                        throw IOException("Invalid TMDB API key or token (HTTP 401).")
                    }
                    throw IOException("TMDB error HTTP ${response.code}")
                }
                response.body?.string() ?: throw IOException("Empty TMDB response")
            }
        } finally {
            cancelHandle?.dispose()
        }
    }

    private suspend inline fun <reified T> tmdbGet(
        endpoint: String,
        params: Map<String, String> = emptyMap(),
        bypassHttpCache: Boolean = false
    ): T = withContext(Dispatchers.IO) {
        val body = tmdbGetRaw(endpoint, params, bypassHttpCache)
        json.decodeFromString<T>(body)
    }

    private data class FeedSlot(
        val slug: String,
        val endpoint: String,
        val params: Map<String, String> = emptyMap(),
        val tagType: String? = null
    )

    private val allFeedSlots = listOf(
        FeedSlot("trending", "/trending/all/week"),
        FeedSlot("popularMovies", "/movie/popular", mapOf("page" to "1"), "movie"),
        FeedSlot("popularTV", "/tv/popular", mapOf("page" to "1"), "tv"),
        FeedSlot("nowPlaying", "/movie/now_playing", tagType = "movie"),
        FeedSlot("topRated", "/movie/top_rated", tagType = "movie"),
        FeedSlot("topTV", "/tv/top_rated", tagType = "tv"),
        FeedSlot("actionMovies", "/discover/movie", mapOf("with_genres" to "28", "sort_by" to "popularity.desc"), "movie"),
        FeedSlot("sciFiMovies", "/discover/movie", mapOf("with_genres" to "878", "sort_by" to "popularity.desc"), "movie"),
        FeedSlot("animationMovies", "/discover/movie", mapOf("with_genres" to "16", "sort_by" to "popularity.desc"), "movie"),
        FeedSlot("thrillerMovies", "/discover/movie", mapOf("with_genres" to "53", "sort_by" to "popularity.desc"), "movie"),
        FeedSlot("comedyMovies", "/discover/movie", mapOf("with_genres" to "35", "sort_by" to "popularity.desc"), "movie"),
        FeedSlot("horrorMovies", "/discover/movie", mapOf("with_genres" to "27", "sort_by" to "popularity.desc"), "movie"),
        FeedSlot("trendingTV", "/trending/tv/week", tagType = "tv"),
        FeedSlot("dramaTV", "/discover/tv", mapOf("with_genres" to "18", "sort_by" to "popularity.desc"), "tv"),
        FeedSlot("comedyTV", "/discover/tv", mapOf("with_genres" to "35", "sort_by" to "popularity.desc"), "tv"),
        FeedSlot("sciFiTV", "/discover/tv", mapOf("with_genres" to "10765", "sort_by" to "popularity.desc"), "tv"),
        FeedSlot("crimeTV", "/discover/tv", mapOf("with_genres" to "80", "sort_by" to "popularity.desc"), "tv")
    )

    private fun initialSlugsFor(priority: String): Set<String> = when (priority.lowercase(Locale.US)) {
        "shows" -> setOf("trendingTV", "popularTV", "dramaTV")
        "movies" -> setOf("trending", "nowPlaying", "popularMovies")
        else -> setOf("trending", "popularMovies", "popularTV")
    }

    private fun mergeSlots(base: HomeFeed, results: Map<String, List<MediaItem>>, isFullFeed: Boolean): HomeFeed =
        base.copy(
            trending = results["trending"] ?: base.trending,
            popularMovies = results["popularMovies"] ?: base.popularMovies,
            popularTV = results["popularTV"] ?: base.popularTV,
            nowPlaying = results["nowPlaying"] ?: base.nowPlaying,
            topRated = results["topRated"] ?: base.topRated,
            topTV = results["topTV"] ?: base.topTV,
            actionMovies = results["actionMovies"] ?: base.actionMovies,
            sciFiMovies = results["sciFiMovies"] ?: base.sciFiMovies,
            animationMovies = results["animationMovies"] ?: base.animationMovies,
            thrillerMovies = results["thrillerMovies"] ?: base.thrillerMovies,
            comedyMovies = results["comedyMovies"] ?: base.comedyMovies,
            horrorMovies = results["horrorMovies"] ?: base.horrorMovies,
            trendingTV = results["trendingTV"] ?: base.trendingTV,
            dramaTV = results["dramaTV"] ?: base.dramaTV,
            comedyTV = results["comedyTV"] ?: base.comedyTV,
            sciFiTV = results["sciFiTV"] ?: base.sciFiTV,
            crimeTV = results["crimeTV"] ?: base.crimeTV,
            isFullFeed = isFullFeed
        )

    private suspend fun fetchSlots(
        slots: List<FeedSlot>,
        bypassHttpCache: Boolean
    ): Pair<Map<String, List<MediaItem>>, Throwable?> = coroutineScope {
        val deferred = slots.map { slot ->
            slot to async {
                try {
                    val res = tmdbGet<PagedMedia>(slot.endpoint, slot.params, bypassHttpCache)
                    Result.success(slot.tagType?.let { tagMediaType(res.results, it) } ?: res.results)
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    Result.failure(t)
                }
            }
        }
        val map = LinkedHashMap<String, List<MediaItem>>(slots.size)
        var firstError: Throwable? = null
        for ((slot, def) in deferred) {
            val outcome = def.await()
            outcome.onSuccess { map[slot.slug] = it }
                .onFailure {
                    if (it is CancellationException) throw it
                    if (firstError == null) firstError = it
                }
        }
        map to firstError
    }

    /**
     * Fetches only the first 3 above-the-fold rows for [priority] in parallel so the Home
     * screen paints quickly without waiting on all 17 rows or the unused 6-hero detail wave.
     */
    suspend fun fetchInitialHomeFeed(
        priority: String = "home",
        bypassHttpCache: Boolean = false
    ): HomeFeed {
        val keySnapshot = effectiveKey
        if (keySnapshot.isEmpty()) {
            throw IOException("TMDB API Key missing. Please add your free TMDB API key in Settings.")
        }
        val slugs = initialSlugsFor(priority)
        val slots = allFeedSlots.filter { it.slug in slugs }
        val (fetched, firstError) = fetchSlots(slots, bypassHttpCache)
        if (fetched.isEmpty() && firstError != null) {
            throw firstError
        }
        val existing = currentCachedHomeFeed()
        val base = existing ?: HomeFeed(isFullFeed = false)
        val merged = mergeSlots(base, fetched, isFullFeed = existing?.isFullFeed == true && !bypassHttpCache)
        cachedHomeFeedKey = keySnapshot
        cachedHomeFeed = merged
        if (existing == null || !existing.isFullFeed) {
            saveHomeFeedToDisk(keySnapshot, merged)
        }
        return merged
    }

    /**
     * Lazily loads the remaining lower-fold catalog rows and persists the full feed to disk.
     */
    suspend fun fetchRemainingHomeFeed(
        base: HomeFeed,
        priority: String = "home",
        bypassHttpCache: Boolean = false
    ): HomeFeed {
        val keySnapshot = effectiveKey
        if (keySnapshot.isEmpty()) return base
        val alreadyFetched = initialSlugsFor(priority)
        val remaining = allFeedSlots.filterNot { it.slug in alreadyFetched }
        val (fetched, _) = fetchSlots(remaining, bypassHttpCache)
        val latestBase = currentCachedHomeFeed() ?: base
        val merged = mergeSlots(latestBase, fetched, isFullFeed = true)
        cachedHomeFeedKey = keySnapshot
        cachedHomeFeed = merged
        saveHomeFeedToDisk(keySnapshot, merged)
        return merged
    }

    suspend fun fetchHomeFeed(forceRefresh: Boolean = false): HomeFeed {
        val keySnapshot = effectiveKey
        if (!forceRefresh && cachedHomeFeed?.isFullFeed == true && cachedHomeFeedKey == keySnapshot) {
            return cachedHomeFeed!!
        }
        val initial = fetchInitialHomeFeed(priority = "home", bypassHttpCache = forceRefresh)
        return fetchRemainingHomeFeed(base = initial, priority = "home", bypassHttpCache = forceRefresh)
    }

    private fun tagMediaType(items: List<MediaItem>, type: String): List<MediaItem> =
        items.map { item -> if (item.mediaType != null) item else item.copy(mediaType = type) }

    suspend fun search(query: String, category: String = "all", genreId: String? = null): List<MediaItem> {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            val endpoint = when (category) {
                "movie" -> "/search/movie"
                "tv" -> "/search/tv"
                "person" -> "/search/person"
                else -> "/search/multi"
            }
            val res = tmdbGet<PagedMedia>(endpoint, mapOf("query" to trimmed, "include_adult" to "false"))
            return if (category == "movie" || category == "tv" || category == "person") {
                tagMediaType(res.results, category)
            } else {
                res.results
            }
        }

        if (!genreId.isNullOrEmpty() && (category == "movie" || category == "tv")) {
            val res = tmdbGet<PagedMedia>(
                endpoint = "/discover/$category",
                params = mapOf("with_genres" to genreId, "sort_by" to "popularity.desc", "include_adult" to "false")
            )
            return tagMediaType(res.results, category)
        }

        if (category == "movie") {
            return tagMediaType(tmdbGet<PagedMedia>("/movie/popular", mapOf("page" to "1")).results, "movie")
        }
        if (category == "tv") {
            return tagMediaType(tmdbGet<PagedMedia>("/tv/popular", mapOf("page" to "1")).results, "tv")
        }
        return emptyList()
    }

    /**
     * Discovers movies and/or TV series filtered by original language and genre/mood IDs.
     * Supports "popular", "top_rated", and "newest" sorting with in-memory LRU caching.
     */
    suspend fun discover(
        mediaType: String = "all",
        languageCode: String? = null,
        movieGenreIds: String? = null,
        tvGenreIds: String? = null,
        sortMode: String = "popular",
        page: Int = 1
    ): List<MediaItem> {
        val normalizedType = when (mediaType) {
            "movie", "tv" -> mediaType
            else -> "all"
        }
        val lang = languageCode?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotEmpty() }
        val mGenres = movieGenreIds?.trim()?.takeIf { it.isNotEmpty() }
        val tGenres = tvGenreIds?.trim()?.takeIf { it.isNotEmpty() }
        val safePage = page.coerceAtLeast(1)
        val cacheKey = "$normalizedType|${lang.orEmpty()}|${mGenres.orEmpty()}|${tGenres.orEmpty()}|$sortMode|$safePage"
        discoverCache.get(cacheKey)?.let { return it }

        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val minVotes = if (lang != null && lang != "en") "30" else "100"

        suspend fun fetchFor(type: String): List<MediaItem> {
            val isTv = type == "tv"
            val params = LinkedHashMap<String, String>()
            params["include_adult"] = "false"
            params["page"] = safePage.toString()
            when (sortMode) {
                "top_rated" -> {
                    params["sort_by"] = "vote_average.desc"
                    params["vote_count.gte"] = minVotes
                }
                "newest" -> {
                    params["sort_by"] = if (isTv) "first_air_date.desc" else "primary_release_date.desc"
                    params[if (isTv) "first_air_date.lte" else "primary_release_date.lte"] = today
                    params["vote_count.gte"] = if (lang != null && lang != "en") "5" else "15"
                }
                else -> {
                    params["sort_by"] = "popularity.desc"
                }
            }
            if (lang != null) {
                params["with_original_language"] = lang
            }
            val genreParam = if (isTv) tGenres else mGenres
            if (genreParam != null) {
                params["with_genres"] = genreParam
            }
            val res = tmdbGet<PagedMedia>("/discover/$type", params)
            return tagMediaType(res.results, type).filter { !it.posterPath.isNullOrBlank() }
        }

        val combined = when (normalizedType) {
            "movie" -> fetchFor("movie")
            "tv" -> fetchFor("tv")
            else -> coroutineScope {
                val moviesDef = async {
                    try {
                        Result.success(fetchFor("movie"))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Result.failure(e)
                    }
                }
                val tvDef = async {
                    try {
                        Result.success(fetchFor("tv"))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Result.failure(e)
                    }
                }
                val moviesRes = moviesDef.await()
                val tvRes = tvDef.await()
                if (moviesRes.isFailure && tvRes.isFailure) {
                    throw (moviesRes.exceptionOrNull() ?: tvRes.exceptionOrNull()!!)
                }
                val movies = moviesRes.getOrDefault(emptyList())
                val shows = tvRes.getOrDefault(emptyList())
                if (movies.isEmpty() && shows.isEmpty()) {
                    return@coroutineScope emptyList()
                }
                when (sortMode) {
                    "top_rated" -> (movies + shows).sortedByDescending { it.voteAverage ?: 0.0 }
                    "newest" -> (movies + shows).sortedByDescending { it.releaseDate ?: it.firstAirDate ?: "" }
                    else -> {
                        val interleaved = ArrayList<MediaItem>(movies.size + shows.size)
                        val maxLen = maxOf(movies.size, shows.size)
                        for (i in 0 until maxLen) {
                            if (i < movies.size) interleaved.add(movies[i])
                            if (i < shows.size) interleaved.add(shows[i])
                        }
                        interleaved
                    }
                }.distinctBy { "${it.mediaType ?: "m"}:${it.id}" }
            }
        }

        if (combined.isNotEmpty()) {
            discoverCache.put(cacheKey, combined)
        }
        return combined
    }

    suspend fun fetchMovieDetail(id: Int): MovieDetailBundle {
        movieDetailCache.get(id)?.let { return it }
        val payload = tmdbGet<MovieAppendPayload>(
            endpoint = "/movie/$id",
            params = mapOf(
                "append_to_response" to "videos,credits,external_ids,images,release_dates,keywords",
                "include_image_language" to "en,null"
            )
        )
        val detail = MovieDetail(
            id = payload.id,
            title = payload.title,
            tagline = payload.tagline,
            overview = payload.overview,
            posterPath = payload.posterPath,
            backdropPath = payload.backdropPath,
            releaseDate = payload.releaseDate,
            runtime = payload.runtime,
            voteAverage = payload.voteAverage,
            genres = payload.genres,
            status = payload.status,
            budget = payload.budget,
            revenue = payload.revenue,
            imdbId = payload.imdbId,
            externalIds = payload.externalIds,
            logoPath = selectBestLogoPath(payload.images?.logos),
            certification = selectMovieCertification(payload.releaseDates?.results),
            keywords = payload.keywords?.names.orEmpty(),
            contentWarnings = selectMovieContentWarnings(payload.releaseDates?.results)
        )
        val allVideos = payload.videos?.results.orEmpty()
        val trailer = selectBestTrailer(allVideos)
        val bundle = MovieDetailBundle(
            detail = detail,
            cast = payload.credits?.cast.orEmpty(),
            trailer = trailer,
            recommendations = recommendationsCache.get("movie:$id").orEmpty(),
            videos = allVideos
        )
        movieDetailCache.put(id, bundle)
        if (detail.formattedRuntime.isNotEmpty()) {
            runtimeLabelCache.put("movie:$id", detail.formattedRuntime)
        }
        return bundle
    }

    suspend fun fetchTVDetail(id: Int): TVDetailBundle {
        tvDetailCache.get(id)?.let { return it }
        val payload = tmdbGet<TVAppendPayload>(
            endpoint = "/tv/$id",
            params = mapOf(
                "append_to_response" to "videos,credits,external_ids,images,content_ratings,keywords",
                "include_image_language" to "en,null"
            )
        )
        val detail = ShowDetail(
            id = payload.id,
            name = payload.name,
            tagline = payload.tagline,
            overview = payload.overview,
            posterPath = payload.posterPath,
            backdropPath = payload.backdropPath,
            firstAirDate = payload.firstAirDate,
            numberOfSeasons = payload.numberOfSeasons,
            numberOfEpisodes = payload.numberOfEpisodes,
            voteAverage = payload.voteAverage,
            genres = payload.genres,
            status = payload.status,
            seasons = payload.seasons,
            externalIds = payload.externalIds,
            logoPath = selectBestLogoPath(payload.images?.logos),
            certification = selectTVCertification(payload.contentRatings?.results),
            keywords = payload.keywords?.names.orEmpty(),
            contentWarnings = selectTVContentWarnings(payload.contentRatings?.results)
        )
        val allVideos = payload.videos?.results.orEmpty()
        val trailer = selectBestTrailer(allVideos)
        val bundle = TVDetailBundle(
            detail = detail,
            cast = payload.credits?.cast.orEmpty(),
            trailer = trailer,
            recommendations = recommendationsCache.get("tv:$id").orEmpty(),
            videos = allVideos
        )
        tvDetailCache.put(id, bundle)
        detail.numberOfSeasons?.takeIf { it > 0 }?.let { count ->
            runtimeLabelCache.put("tv:$id", if (count == 1) "1 Season" else "$count Seasons")
        }
        return bundle
    }

    suspend fun fetchRecommendations(id: Int, mediaType: MediaType): List<MediaItem> {
        if (mediaType == MediaType.PERSON || id <= 0 || !hasKey) return emptyList()
        val type = if (mediaType == MediaType.TV) "tv" else "movie"
        val cacheKey = "$type:$id"
        recommendationsCache.get(cacheKey)?.let { return it }
        val primary = runCatching { tmdbGet<PagedMedia>("/$type/$id/recommendations").results }.getOrDefault(emptyList())
        val combined = if (primary.size >= 10) {
            primary
        } else {
            val similar = runCatching { tmdbGet<PagedMedia>("/$type/$id/similar").results }.getOrDefault(emptyList())
            primary + similar
        }
        val unique = tagMediaType(combined.distinctBy { it.id }.filter { it.id != id }.take(16), type)
        recommendationsCache.put(cacheKey, unique)
        return unique
    }

    suspend fun fetchRuntimeOrSeasons(id: Int, mediaType: MediaType): String? {
        if (mediaType == MediaType.PERSON || id <= 0 || !hasKey) return null
        val type = if (mediaType == MediaType.TV) "tv" else "movie"
        val cacheKey = "$type:$id"
        cachedRuntimeOrSeasons(id, mediaType)?.let { return it }
        if (runtimeLabelCache.get(cacheKey) == "") return null
        val payload = runCatching { tmdbGet<RuntimePayload>("/$type/$id") }.getOrNull() ?: return null
        val label = if (mediaType == MediaType.TV) {
            payload.numberOfSeasons?.takeIf { it > 0 }?.let { if (it == 1) "1 Season" else "$it Seasons" }
        } else {
            payload.runtime?.takeIf { it > 0 }?.let { r ->
                val h = r / 60
                val m = r % 60
                if (h > 0) "${h}h ${m}m" else "${m}m"
            }
        }
        runtimeLabelCache.put(cacheKey, label ?: "")
        return label
    }

    suspend fun fetchVideos(tmdbId: Int, mediaType: MediaType): List<VideoItem> {
        if (mediaType == MediaType.PERSON || tmdbId <= 0 || !hasKey) return emptyList()
        val type = if (mediaType == MediaType.TV) "tv" else "movie"
        val cacheKey = "$type:$tmdbId"
        videosCache.get(cacheKey)?.let { return it }
        val results = tmdbGet<VideosBlock>("/$type/$tmdbId/videos").results
        videosCache.put(cacheKey, results)
        return results
    }

    @Immutable
    data class QuickCardEnrichment(
        val logoUrl: String?,
        val backdropUrl: String?,
        val certification: String?,
        val runtimeOrSeasons: String?,
        val genres: List<String>,
        val overview: String? = null
    )

    fun cachedQuickCardEnrichment(tmdbId: Int, mediaType: MediaType): QuickCardEnrichment? {
        if (mediaType == MediaType.PERSON || tmdbId <= 0) return null
        val type = if (mediaType == MediaType.TV) "tv" else "movie"
        return quickEnrichmentCache.get("$type:$tmdbId")
    }

    suspend fun fetchQuickCardEnrichment(tmdbId: Int, mediaType: MediaType): QuickCardEnrichment? {
        if (mediaType == MediaType.PERSON || tmdbId <= 0 || !hasKey) return null
        val type = if (mediaType == MediaType.TV) "tv" else "movie"
        val cacheKey = "$type:$tmdbId"
        quickEnrichmentCache.get(cacheKey)?.let { return it }
        val result = if (mediaType == MediaType.TV) {
            val payload = tmdbGet<TVAppendPayload>(
                endpoint = "/tv/$tmdbId",
                params = mapOf(
                    "append_to_response" to "images,content_ratings",
                    "include_image_language" to "en,null"
                )
            )
            val seasons = payload.numberOfSeasons ?: 0
            val episodes = payload.numberOfEpisodes ?: 0
            val seasonText = when {
                seasons == 1 && episodes > 0 -> if (episodes == 1) "1 Episode" else "$episodes Episodes"
                seasons > 1 -> "$seasons Seasons"
                seasons == 1 -> "1 Season"
                episodes > 0 -> if (episodes == 1) "1 Episode" else "$episodes Episodes"
                else -> null
            }
            QuickCardEnrichment(
                logoUrl = selectBestLogoPath(payload.images?.logos)?.let { "https://image.tmdb.org/t/p/w500$it" },
                backdropUrl = payload.backdropPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w780$it" },
                certification = selectTVCertification(payload.contentRatings?.results),
                runtimeOrSeasons = seasonText,
                genres = payload.genres.orEmpty().map { it.name }.filter { it.isNotBlank() }.take(3),
                overview = payload.overview?.takeIf { it.isNotBlank() }
            )
        } else {
            val payload = tmdbGet<MovieAppendPayload>(
                endpoint = "/movie/$tmdbId",
                params = mapOf(
                    "append_to_response" to "images,release_dates",
                    "include_image_language" to "en,null"
                )
            )
            val runtimeText = payload.runtime?.takeIf { it > 0 }?.let { r ->
                val h = r / 60
                val m = r % 60
                if (h > 0) "${h}h ${m}m" else "${m}m"
            }
            QuickCardEnrichment(
                logoUrl = selectBestLogoPath(payload.images?.logos)?.let { "https://image.tmdb.org/t/p/w500$it" },
                backdropUrl = payload.backdropPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w780$it" },
                certification = selectMovieCertification(payload.releaseDates?.results),
                runtimeOrSeasons = runtimeText,
                genres = payload.genres.orEmpty().map { it.name }.filter { it.isNotBlank() }.take(3),
                overview = payload.overview?.takeIf { it.isNotBlank() }
            )
        }
        quickEnrichmentCache.put(cacheKey, result)
        return result
    }

    fun selectBestTrailer(
        videos: List<VideoItem>,
        preferredLang: String = Locale.getDefault().language.ifBlank { "en" }
    ): VideoItem? {
        val youtubeVideos = videos.filter { it.site.equals("YouTube", ignoreCase = true) && it.key.isNotBlank() }
        if (youtubeVideos.isEmpty()) return null
        return youtubeVideos.sortedWith(
            compareByDescending<VideoItem> { it.type.equals("Trailer", ignoreCase = true) }
                .thenByDescending { it.official == true }
                .thenByDescending {
                    val lang = it.iso6391?.lowercase(Locale.US)
                    when {
                        lang == preferredLang.lowercase(Locale.US) -> 3
                        lang == "en" -> 2
                        lang.isNullOrBlank() -> 1
                        else -> 0
                    }
                }
                .thenByDescending { it.publishedAt.orEmpty() }
        ).firstOrNull()
    }

    suspend fun fetchSeasonEpisodes(tvId: Int, season: Int): List<EpisodeItem> {
        val cacheKey = "$tvId:$season"
        seasonEpisodesCache.get(cacheKey)?.let { return it }
        val episodes = tmdbGet<SeasonResponse>("/tv/$tvId/season/$season").episodes
        seasonEpisodesCache.put(cacheKey, episodes)
        return episodes
    }

    suspend fun fetchPersonDetail(id: Int): PersonDetailBundle {
        personDetailCache.get(id)?.let { return it }
        val payload = tmdbGet<PersonPayload>(
            endpoint = "/person/$id",
            params = mapOf("append_to_response" to "combined_credits")
        )
        val person = PersonDetail(
            id = payload.id,
            name = payload.name,
            biography = payload.biography,
            birthday = payload.birthday,
            deathday = payload.deathday,
            placeOfBirth = payload.placeOfBirth,
            knownForDepartment = payload.knownForDepartment,
            profilePath = payload.profilePath
        )
        val all = (payload.combinedCredits?.cast.orEmpty()) + (payload.combinedCredits?.crew.orEmpty())
        val seen = HashSet<String>()
        val credits = mutableListOf<MediaItem>()
        for (item in all) {
            if (item.posterPath == null) continue
            val type = item.mediaType ?: if (item.title != null) "movie" else "tv"
            val key = "$type:${item.id}"
            if (seen.add(key)) {
                credits.add(item)
            }
        }
        credits.sortByDescending { it.voteAverage ?: 0.0 }
        val bundle = PersonDetailBundle(person = person, credits = credits.take(24))
        personDetailCache.put(id, bundle)
        return bundle
    }

    suspend fun resolveImdbId(tmdbId: Int, mediaType: MediaType): String? {
        if (mediaType == MediaType.PERSON || tmdbId <= 0) return null
        val type = if (mediaType == MediaType.TV) "tv" else "movie"
        val cacheKey = "$type:$tmdbId"
        imdbIdCache.get(cacheKey)?.let { return it.takeIf { id -> id.isNotEmpty() } }
        val fromDetail = if (mediaType == MediaType.TV) {
            tvDetailCache.get(tmdbId)?.detail?.resolvedImdbId
        } else {
            movieDetailCache.get(tmdbId)?.detail?.resolvedImdbId
        }
        if (!fromDetail.isNullOrBlank()) {
            imdbIdCache.put(cacheKey, fromDetail)
            return fromDetail
        }
        val path = "/$type/$tmdbId/external_ids"
        val resolved = runCatching { tmdbGet<ExternalIDs>(path).imdbId }.getOrNull()
        if (!resolved.isNullOrBlank()) {
            imdbIdCache.put(cacheKey, resolved)
        }
        return resolved
    }

    suspend fun testKey(candidateKey: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val key = candidateKey.trim()
        if (key.isEmpty()) return@withContext false to "Enter a TMDB API key or token."

        val isBearer = key.startsWith("ey") || key.length > 40
        val urlBuilder = "$baseUrl/authentication".toHttpUrl().newBuilder()
        if (!isBearer) {
            urlBuilder.addQueryParameter("api_key", key)
        }
        val reqBuilder = Request.Builder().url(urlBuilder.build())
        if (isBearer) {
            reqBuilder.header("Authorization", "Bearer $key")
        }

        try {
            client.newCall(reqBuilder.build()).execute().use { res ->
                if (res.isSuccessful) {
                    true to "Valid TMDB Key · Connected successfully!"
                } else {
                    false to "Invalid TMDB API Key (HTTP ${res.code})."
                }
            }
        } catch (e: Exception) {
            false to "Network error: ${e.localizedMessage ?: "Connection failed"}"
        }
    }

    private fun selectBestLogoPath(logos: List<TMDBLogoAsset>?): String? {
        if (logos.isNullOrEmpty()) return null
        val raster = logos.filter { asset ->
            val lower = asset.filePath.lowercase()
            lower.isNotEmpty() && !lower.endsWith(".svg")
        }
        if (raster.isEmpty()) return null
        return raster.sortedWith(
            compareByDescending<TMDBLogoAsset> {
                when (it.iso6391) {
                    "en" -> 2
                    null, "" -> 1
                    else -> 0
                }
            }
                .thenByDescending { it.voteAverage ?: 0.0 }
                .thenByDescending { it.aspectRatio ?: 1.0 }
        ).firstOrNull()?.filePath
    }

    private fun selectMovieCertification(results: List<TMDBCountryRelease>?): String? {
        if (results.isNullOrEmpty()) return null
        val us = results.firstOrNull { it.iso31661 == "US" }
        val usCert = us?.releaseDates?.mapNotNull { it.certification?.trim() }?.firstOrNull { it.isNotEmpty() }
        if (usCert != null) return usCert
        for (country in results) {
            val cert = country.releaseDates.mapNotNull { it.certification?.trim() }.firstOrNull { it.isNotEmpty() }
            if (cert != null) return cert
        }
        return null
    }

    private fun selectTVCertification(results: List<TMDBContentRatingEntry>?): String? {
        if (results.isNullOrEmpty()) return null
        val us = results.firstOrNull { it.iso31661 == "US" }?.rating?.trim()
        if (!us.isNullOrEmpty()) return us
        return results.map { it.rating.trim() }.firstOrNull { it.isNotEmpty() }
    }

    private fun selectMovieContentWarnings(results: List<TMDBCountryRelease>?): List<String> {
        if (results.isNullOrEmpty()) return emptyList()
        val us = results.firstOrNull { it.iso31661 == "US" }
            ?.releaseDates.orEmpty()
            .flatMap { it.descriptors.orEmpty() }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        if (us.isNotEmpty()) return us.take(4)
        return results.asSequence()
            .flatMap { it.releaseDates.asSequence() }
            .flatMap { it.descriptors.orEmpty().asSequence() }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(4)
            .toList()
    }

    private fun selectTVContentWarnings(results: List<TMDBContentRatingEntry>?): List<String> {
        if (results.isNullOrEmpty()) return emptyList()
        val us = results.firstOrNull { it.iso31661 == "US" }
            ?.descriptors.orEmpty()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        if (us.isNotEmpty()) return us.take(4)
        return results.asSequence()
            .flatMap { it.descriptors.orEmpty().asSequence() }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(4)
            .toList()
    }
}
