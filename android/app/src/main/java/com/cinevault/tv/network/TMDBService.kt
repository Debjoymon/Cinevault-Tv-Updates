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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

@Immutable
data class HomeFeed(
    val hero: MovieDetail?,
    val heroes: List<MovieDetail>,
    val trending: List<MediaItem>,
    val popularMovies: List<MediaItem>,
    val popularTV: List<MediaItem>,
    val nowPlaying: List<MediaItem>,
    val topRated: List<MediaItem>,
    val topTV: List<MediaItem>,
    val actionMovies: List<MediaItem>,
    val sciFiMovies: List<MediaItem>,
    val animationMovies: List<MediaItem>,
    val thrillerMovies: List<MediaItem>,
    val comedyMovies: List<MediaItem>,
    val horrorMovies: List<MediaItem>,
    val trendingTV: List<MediaItem> = emptyList(),
    val dramaTV: List<MediaItem> = emptyList(),
    val comedyTV: List<MediaItem> = emptyList(),
    val sciFiTV: List<MediaItem> = emptyList(),
    val crimeTV: List<MediaItem> = emptyList()
)

@Immutable
data class MovieDetailBundle(
    val detail: MovieDetail,
    val cast: List<CastMember>,
    val trailer: VideoItem?,
    val recommendations: List<MediaItem>
)

@Immutable
data class TVDetailBundle(
    val detail: ShowDetail,
    val cast: List<CastMember>,
    val trailer: VideoItem?,
    val recommendations: List<MediaItem>
)

@Immutable
data class PersonDetailBundle(
    val person: PersonDetail,
    val credits: List<MediaItem>
)

class TMDBService(context: Context) {
    private val prefs = context.getSharedPreferences("cinevault_prefs", Context.MODE_PRIVATE)
    private val keyPref = "user_tmdb_key"

    private val _userApiKey = MutableStateFlow(prefs.getString(keyPref, "") ?: "")
    val userApiKey: StateFlow<String> = _userApiKey.asStateFlow()

    val effectiveKey: String
        get() = _userApiKey.value.trim()

    val hasKey: Boolean
        get() = effectiveKey.isNotEmpty()

    private var cachedHomeFeedKey: String? = null
    private var cachedHomeFeed: HomeFeed? = null

    private val movieDetailCache = LruCache<Int, MovieDetailBundle>(60)
    private val tvDetailCache = LruCache<Int, TVDetailBundle>(60)
    private val recommendationsCache = LruCache<String, List<MediaItem>>(60)
    private val runtimeLabelCache = LruCache<String, String>(120)

    fun currentCachedHomeFeed(): HomeFeed? =
        if (cachedHomeFeedKey == effectiveKey) cachedHomeFeed else null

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
        movieDetailCache.evictAll()
        tvDetailCache.evictAll()
        recommendationsCache.evictAll()
        runtimeLabelCache.evictAll()
        _userApiKey.value = trimmed
    }

    private val baseUrl = "https://api.themoviedb.org/3"

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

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
    private data class HeroMoviePayload(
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
        val images: TMDBImagesBlock? = null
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

    private suspend inline fun <reified T> tmdbGet(
        endpoint: String,
        params: Map<String, String> = emptyMap()
    ): T = withContext(Dispatchers.IO) {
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

        client.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                if (response.code == 401) {
                    throw IOException("Invalid TMDB API key or token (HTTP 401).")
                }
                throw IOException("TMDB error HTTP ${response.code}")
            }
            val body = response.body?.string() ?: throw IOException("Empty TMDB response")
            json.decodeFromString<T>(body)
        }
    }

    suspend fun fetchHomeFeed(forceRefresh: Boolean = false): HomeFeed {
        val keySnapshot = effectiveKey
        if (!forceRefresh && cachedHomeFeed != null && cachedHomeFeedKey == keySnapshot) {
            return cachedHomeFeed!!
        }
        val fresh = coroutineScope {
        val trendingDef = async { tmdbGet<PagedMedia>("/trending/all/week") }
        val popularMoviesDef = async { tmdbGet<PagedMedia>("/movie/popular", mapOf("page" to "1")) }
        val popularTVDef = async { tmdbGet<PagedMedia>("/tv/popular", mapOf("page" to "1")) }
        val nowPlayingDef = async { tmdbGet<PagedMedia>("/movie/now_playing") }
        val topRatedDef = async { tmdbGet<PagedMedia>("/movie/top_rated") }
        val topTVDef = async { tmdbGet<PagedMedia>("/tv/top_rated") }

        val actionDef = async {
            tmdbGet<PagedMedia>("/discover/movie", mapOf("with_genres" to "28", "sort_by" to "popularity.desc"))
        }
        val sciFiDef = async {
            tmdbGet<PagedMedia>("/discover/movie", mapOf("with_genres" to "878", "sort_by" to "popularity.desc"))
        }
        val animationDef = async {
            tmdbGet<PagedMedia>("/discover/movie", mapOf("with_genres" to "16", "sort_by" to "popularity.desc"))
        }
        val thrillerDef = async {
            tmdbGet<PagedMedia>("/discover/movie", mapOf("with_genres" to "53", "sort_by" to "popularity.desc"))
        }
        val comedyDef = async {
            tmdbGet<PagedMedia>("/discover/movie", mapOf("with_genres" to "35", "sort_by" to "popularity.desc"))
        }
        val horrorDef = async {
            tmdbGet<PagedMedia>("/discover/movie", mapOf("with_genres" to "27", "sort_by" to "popularity.desc"))
        }
        val trendingTVDef = async {
            runCatching { tmdbGet<PagedMedia>("/trending/tv/week") }.getOrDefault(PagedMedia())
        }
        val dramaTVDef = async {
            runCatching {
                tmdbGet<PagedMedia>("/discover/tv", mapOf("with_genres" to "18", "sort_by" to "popularity.desc"))
            }.getOrDefault(PagedMedia())
        }
        val comedyTVDef = async {
            runCatching {
                tmdbGet<PagedMedia>("/discover/tv", mapOf("with_genres" to "35", "sort_by" to "popularity.desc"))
            }.getOrDefault(PagedMedia())
        }
        val sciFiTVDef = async {
            runCatching {
                tmdbGet<PagedMedia>("/discover/tv", mapOf("with_genres" to "10765", "sort_by" to "popularity.desc"))
            }.getOrDefault(PagedMedia())
        }
        val crimeTVDef = async {
            runCatching {
                tmdbGet<PagedMedia>("/discover/tv", mapOf("with_genres" to "80", "sort_by" to "popularity.desc"))
            }.getOrDefault(PagedMedia())
        }

        val trending = trendingDef.await()
        val popularMovies = popularMoviesDef.await()
        val popularTV = popularTVDef.await()
        val nowPlaying = nowPlayingDef.await()
        val topRated = topRatedDef.await()
        val topTV = topTVDef.await()
        val action = actionDef.await()
        val sciFi = sciFiDef.await()
        val animation = animationDef.await()
        val thriller = thrillerDef.await()
        val comedy = comedyDef.await()
        val horror = horrorDef.await()
        val trendingTV = trendingTVDef.await()
        val dramaTV = dramaTVDef.await()
        val comedyTV = comedyTVDef.await()
        val sciFiTV = sciFiTVDef.await()
        val crimeTV = crimeTVDef.await()

        val candidateIds = mutableListOf<Int>()
        for (item in (trending.results + popularMovies.results)) {
            if (item.posterPath != null && (item.mediaType == "movie" || item.title != null)) {
                if (!candidateIds.contains(item.id)) {
                    candidateIds.add(item.id)
                }
            }
            if (candidateIds.size >= 6) break
        }

        val heroList = candidateIds.map { id ->
            async {
                runCatching {
                    val payload = tmdbGet<HeroMoviePayload>(
                        endpoint = "/movie/$id",
                        params = mapOf(
                            "append_to_response" to "external_ids,images",
                            "include_image_language" to "en,null"
                        )
                    )
                    MovieDetail(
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
                        textlessPosterPath = selectBestTextlessPosterPath(payload.images?.posters)
                    )
                }.getOrNull()
            }
        }.awaitAll().filterNotNull()

        HomeFeed(
            hero = heroList.firstOrNull(),
            heroes = heroList,
            trending = trending.results,
            popularMovies = tagMediaType(popularMovies.results, "movie"),
            popularTV = tagMediaType(popularTV.results, "tv"),
            nowPlaying = tagMediaType(nowPlaying.results, "movie"),
            topRated = tagMediaType(topRated.results, "movie"),
            topTV = tagMediaType(topTV.results, "tv"),
            actionMovies = tagMediaType(action.results, "movie"),
            sciFiMovies = tagMediaType(sciFi.results, "movie"),
            animationMovies = tagMediaType(animation.results, "movie"),
            thrillerMovies = tagMediaType(thriller.results, "movie"),
            comedyMovies = tagMediaType(comedy.results, "movie"),
            horrorMovies = tagMediaType(horror.results, "movie"),
            trendingTV = tagMediaType(trendingTV.results, "tv"),
            dramaTV = tagMediaType(dramaTV.results, "tv"),
            comedyTV = tagMediaType(comedyTV.results, "tv"),
            sciFiTV = tagMediaType(sciFiTV.results, "tv"),
            crimeTV = tagMediaType(crimeTV.results, "tv")
        )
        }
        cachedHomeFeedKey = keySnapshot
        cachedHomeFeed = fresh
        return fresh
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
        val trailer = selectBestTrailer(payload.videos?.results.orEmpty())
        val bundle = MovieDetailBundle(
            detail = detail,
            cast = payload.credits?.cast.orEmpty(),
            trailer = trailer,
            recommendations = recommendationsCache.get("movie:$id").orEmpty()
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
        val trailer = selectBestTrailer(payload.videos?.results.orEmpty())
        val bundle = TVDetailBundle(
            detail = detail,
            cast = payload.credits?.cast.orEmpty(),
            trailer = trailer,
            recommendations = recommendationsCache.get("tv:$id").orEmpty()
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
        val endpoint = if (mediaType == MediaType.TV) "/tv/$tmdbId/videos" else "/movie/$tmdbId/videos"
        return tmdbGet<VideosBlock>(endpoint).results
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

    suspend fun fetchQuickCardEnrichment(tmdbId: Int, mediaType: MediaType): QuickCardEnrichment? {
        if (mediaType == MediaType.PERSON || tmdbId <= 0 || !hasKey) return null
        return if (mediaType == MediaType.TV) {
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
                backdropUrl = payload.backdropPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w1280$it" },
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
                backdropUrl = payload.backdropPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w1280$it" },
                certification = selectMovieCertification(payload.releaseDates?.results),
                runtimeOrSeasons = runtimeText,
                genres = payload.genres.orEmpty().map { it.name }.filter { it.isNotBlank() }.take(3),
                overview = payload.overview?.takeIf { it.isNotBlank() }
            )
        }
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

    suspend fun fetchSeasonEpisodes(tvId: Int, season: Int): List<EpisodeItem> =
        tmdbGet<SeasonResponse>("/tv/$tvId/season/$season").episodes

    suspend fun fetchPersonDetail(id: Int): PersonDetailBundle {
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
        return PersonDetailBundle(person = person, credits = credits.take(24))
    }

    suspend fun resolveImdbId(tmdbId: Int, mediaType: MediaType): String? {
        if (mediaType == MediaType.PERSON || tmdbId <= 0) return null
        val path = if (mediaType == MediaType.TV) "/tv/$tmdbId/external_ids" else "/movie/$tmdbId/external_ids"
        return runCatching { tmdbGet<ExternalIDs>(path).imdbId }.getOrNull()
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

    private fun selectBestTextlessPosterPath(posters: List<TMDBLogoAsset>?): String? {
        if (posters.isNullOrEmpty()) return null
        val portrait = posters.filter { asset ->
            val lower = asset.filePath.lowercase()
            val ratio = asset.aspectRatio ?: 0.667
            lower.isNotEmpty() && !lower.endsWith(".svg") && ratio < 0.9
        }
        val textless = portrait.filter { it.iso6391.isNullOrEmpty() }
        val pool = textless.ifEmpty { portrait }
        return pool.maxByOrNull { it.voteAverage ?: 0.0 }?.filePath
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
