package com.cinevault.tv.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale
import java.util.UUID

@Serializable
enum class MediaType(val rawValue: String) {
    @SerialName("movie") MOVIE("movie"),
    @SerialName("tv") TV("tv"),
    @SerialName("person") PERSON("person")
}

@Immutable
@Serializable
data class Genre(
    val id: Int,
    val name: String
)

@Immutable
@Serializable
data class ExternalIDs(
    @SerialName("imdb_id") val imdbId: String? = null,
    @SerialName("tvdb_id") val tvdbId: Int? = null
)

@Immutable
@Serializable
data class SeasonInfo(
    val id: Int,
    val name: String,
    @SerialName("season_number") val seasonNumber: Int,
    @SerialName("episode_count") val episodeCount: Int? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("air_date") val airDate: String? = null
)

@Immutable
@Serializable
data class MediaItem(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    val overview: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("profile_path") val profilePath: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("media_type") val mediaType: String? = null,
    @SerialName("genre_ids") val genreIds: List<Int>? = null,
    @SerialName("known_for_department") val knownForDepartment: String? = null
) {
    val displayTitle: String
        get() = title?.takeIf { it.isNotBlank() } ?: name?.takeIf { it.isNotBlank() } ?: "Untitled"

    val year: String
        get() {
            val date = releaseDate ?: firstAirDate ?: ""
            return if (date.length >= 4) date.substring(0, 4) else ""
        }

    val formattedRating: String
        get() {
            val r = voteAverage ?: return "NR"
            return if (r > 0.0) String.format(Locale.US, "%.1f", r) else "NR"
        }

    val resolvedPosterPath: String?
        get() = posterPath ?: profilePath

    val posterURL: String?
        get() = resolvedPosterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" }

    val cardPosterURL: String?
        get() = resolvedPosterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w342$it" }

    val backdropURL: String?
        get() = backdropPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w1280$it" }

    val cardBackdropURL: String?
        get() = backdropPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w780$it" }

    val resolvedMediaType: MediaType
        get() = when {
            mediaType == "person" || (knownForDepartment != null && title == null && firstAirDate == null) -> MediaType.PERSON
            mediaType == "tv" || (name != null && title == null) -> MediaType.TV
            else -> MediaType.MOVIE
        }

    fun toWatchTarget(savedProgress: PlaybackProgressItem? = null): WatchTarget {
        val isTV = resolvedMediaType == MediaType.TV
        return WatchTarget(
            tmdbId = id,
            mediaType = if (isTV) MediaType.TV else MediaType.MOVIE,
            title = displayTitle,
            year = year,
            posterPath = resolvedPosterPath,
            backdropURL = backdropURL,
            imdbId = savedProgress?.imdbId,
            season = if (isTV) (savedProgress?.season ?: 1) else null,
            episode = if (isTV) (savedProgress?.episode ?: 1) else null,
            episodeTitle = if (isTV) savedProgress?.episodeTitle else null,
            seasons = emptyList(),
            initialStreamURL = savedProgress?.streamURLString?.takeIf { it.isNotBlank() },
            initialStreamTitle = savedProgress?.streamTitle,
            resumeTimeSeconds = savedProgress?.positionSeconds
        )
    }
}

@Immutable
@Serializable
data class MovieDetail(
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
    @SerialName("logo_path") val logoPath: String? = null,
    val certification: String? = null,
    @SerialName("textless_poster_path") val textlessPosterPath: String? = null,
    val keywords: List<String> = emptyList(),
    val contentWarnings: List<String> = emptyList()
) {
    val resolvedImdbId: String?
        get() = imdbId?.takeIf { it.isNotBlank() } ?: externalIds?.imdbId?.takeIf { it.isNotBlank() }

    val posterURL: String?
        get() = posterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" }

    val textlessPosterURL: String?
        get() = textlessPosterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w780$it" }

    val backdropURL: String?
        get() = backdropPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w1280$it" }

    val cardBackdropURL: String?
        get() = backdropPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w780$it" }

    val logoURL: String?
        get() = logoPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" }

    val formattedRuntime: String
        get() {
            val r = runtime ?: return ""
            if (r <= 0) return ""
            val hours = r / 60
            val minutes = r % 60
            return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
        }

    val year: String
        get() {
            val date = releaseDate ?: return ""
            return if (date.length >= 4) date.substring(0, 4) else ""
        }
}

@Immutable
@Serializable
data class ShowDetail(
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
    @SerialName("logo_path") val logoPath: String? = null,
    val certification: String? = null,
    val keywords: List<String> = emptyList(),
    val contentWarnings: List<String> = emptyList()
) {
    val resolvedImdbId: String?
        get() = externalIds?.imdbId?.takeIf { it.isNotBlank() }

    val posterURL: String?
        get() = posterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" }

    val backdropURL: String?
        get() = backdropPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w1280$it" }

    val cardBackdropURL: String?
        get() = backdropPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w780$it" }

    val logoURL: String?
        get() = logoPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" }

    val year: String
        get() {
            val date = firstAirDate ?: return ""
            return if (date.length >= 4) date.substring(0, 4) else ""
        }
}

@Immutable
@Serializable
data class CastMember(
    val id: Int,
    val name: String,
    val character: String? = null,
    @SerialName("profile_path") val profilePath: String? = null
) {
    val photoURL: String?
        get() = profilePath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w185$it" }

    val initials: String
        get() {
            val parts = name.trim().split(Regex("[\\s-]+")).filter { it.isNotEmpty() }
            if (parts.size >= 2) {
                return "${parts.first().first()}${parts.last().first()}".uppercase(Locale.US)
            }
            return parts.firstOrNull()?.take(2)?.uppercase(Locale.US) ?: "?"
        }
}

@Immutable
@Serializable
data class EpisodeItem(
    val id: Int,
    @SerialName("episode_number") val episodeNumber: Int,
    @SerialName("season_number") val seasonNumber: Int,
    val name: String,
    val overview: String? = null,
    @SerialName("still_path") val stillPath: String? = null,
    val runtime: Int? = null
) {
    val stillURL: String?
        get() = stillPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" }

    val formattedRuntime: String
        get() {
            val r = runtime ?: return ""
            if (r <= 0) return ""
            val hours = r / 60
            val minutes = r % 60
            return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
        }
}

@Immutable
@Serializable
data class VideoItem(
    val id: String,
    val key: String,
    val name: String,
    val site: String,
    val type: String,
    val official: Boolean? = null,
    @SerialName("iso_639_1") val iso6391: String? = null,
    @SerialName("published_at") val publishedAt: String? = null
) {
    val youtubeURL: String?
        get() = if (site == "YouTube") "https://www.youtube.com/watch?v=$key" else null
}

@Immutable
@Serializable
data class PersonDetail(
    val id: Int,
    val name: String,
    val biography: String? = null,
    val birthday: String? = null,
    val deathday: String? = null,
    @SerialName("place_of_birth") val placeOfBirth: String? = null,
    @SerialName("known_for_department") val knownForDepartment: String? = null,
    @SerialName("profile_path") val profilePath: String? = null
) {
    val photoURL: String?
        get() = profilePath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" }
}

// MARK: - Watch Target for ExoPlayer

@Immutable
data class WatchTarget(
    val tmdbId: Int,
    val mediaType: MediaType,
    val title: String,
    val year: String,
    val posterPath: String? = null,
    val backdropURL: String? = null,
    val imdbId: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val episodeTitle: String? = null,
    val seasons: List<SeasonInfo> = emptyList(),
    val initialStreamURL: String? = null,
    val initialStreamTitle: String? = null,
    val resumeTimeSeconds: Double? = null
) {
    val id: String
        get() = "${mediaType.rawValue}:$tmdbId:${season ?: 0}:${episode ?: 0}"
}

// MARK: - Continue Watching & Offline Downloads

@Immutable
@Serializable
data class PlaybackProgressItem(
    val tmdbId: Int,
    val mediaType: String,
    val title: String,
    val year: String,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val imdbId: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val episodeTitle: String? = null,
    val streamURLString: String,
    val streamTitle: String,
    val positionSeconds: Double,
    val durationSeconds: Double,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val id: String
        get() = "$mediaType:$tmdbId"

    val progressFraction: Double
        get() = if (durationSeconds > 1.0) (positionSeconds / durationSeconds).coerceIn(0.0, 1.0) else 0.0

    val posterURL: String?
        get() = posterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" }

    val cardPosterURL: String?
        get() = posterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w342$it" }

    val backdropURL: String?
        get() = backdropPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w1280$it" }

    val cardBackdropURL: String?
        get() = backdropPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w780$it" }

    val resolvedMediaType: MediaType
        get() = if (mediaType == "tv") MediaType.TV else MediaType.MOVIE

    val formattedRemaining: String
        get() {
            val remaining = (durationSeconds - positionSeconds).toInt().coerceAtLeast(0)
            val mins = remaining / 60
            return if (mins >= 60) "${mins / 60}h ${mins % 60}m left" else "${mins.coerceAtLeast(1)}m left"
        }

    fun toWatchTarget(): WatchTarget = WatchTarget(
        tmdbId = tmdbId,
        mediaType = resolvedMediaType,
        title = title,
        year = year,
        posterPath = posterPath,
        backdropURL = backdropURL,
        imdbId = imdbId,
        season = season,
        episode = episode,
        episodeTitle = episodeTitle,
        seasons = emptyList(),
        initialStreamURL = streamURLString,
        initialStreamTitle = streamTitle,
        resumeTimeSeconds = positionSeconds
    )

    fun toMediaItem(): MediaItem = MediaItem(
        id = tmdbId,
        title = if (resolvedMediaType == MediaType.MOVIE) title else null,
        name = if (resolvedMediaType == MediaType.TV) title else null,
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = if (resolvedMediaType == MediaType.MOVIE && year.isNotEmpty()) "$year-01-01" else null,
        firstAirDate = if (resolvedMediaType == MediaType.TV && year.isNotEmpty()) "$year-01-01" else null,
        mediaType = resolvedMediaType.rawValue
    )
}

@Serializable
enum class OfflineDownloadState {
    DOWNLOADING,
    COMPLETED,
    FAILED
}

@Immutable
@Serializable
data class OfflineDownloadItem(
    val id: String,
    val tmdbId: Int,
    val mediaType: String,
    val title: String,
    val subtitle: String? = null,
    val posterPath: String? = null,
    val sourceURLString: String,
    val localUriString: String? = null,
    val progress: Double = 0.0,
    val state: OfflineDownloadState = OfflineDownloadState.DOWNLOADING,
    val errorMessage: String? = null,
    val downloadedAtMillis: Long = System.currentTimeMillis()
) {
    val posterURL: String?
        get() = posterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" }

    val cardPosterURL: String?
        get() = posterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w342$it" }
}

// MARK: - Stremio Addon & Stream Models

@Immutable
@Serializable
data class StremioCatalogDecl(
    val type: String,
    @SerialName("id") val catalogId: String,
    val name: String? = null
) {
    val id: String get() = "$type:$catalogId"
}

object StremioResourcesSerializer : KSerializer<List<String>> {
    private val delegate = ListSerializer(String.serializer())
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): List<String> {
        val jsonDecoder = decoder as? JsonDecoder ?: return delegate.deserialize(decoder)
        val element: JsonElement = jsonDecoder.decodeJsonElement()
        if (element !is JsonArray) return emptyList()
        return element.mapNotNull { item ->
            when (item) {
                is JsonPrimitive -> item.contentOrNull
                is JsonObject -> item["name"]?.jsonPrimitive?.contentOrNull
                else -> null
            }
        }
    }

    override fun serialize(encoder: Encoder, value: List<String>) {
        delegate.serialize(encoder, value)
    }
}

@Immutable
@Serializable
data class StremioManifest(
    val id: String,
    val version: String = "1.0.0",
    val name: String,
    val description: String? = null,
    val types: List<String> = emptyList(),
    @Serializable(with = StremioResourcesSerializer::class)
    val resources: List<String> = emptyList(),
    val idPrefixes: List<String>? = null,
    val catalogs: List<StremioCatalogDecl>? = null
)

@Immutable
@Serializable
data class InstalledAddon(
    val installKey: String,
    val manifestUrl: String,
    val baseUrl: String,
    val enabled: Boolean = true,
    val installedAtMillis: Long = System.currentTimeMillis(),
    val manifest: StremioManifest
) {
    val id: String get() = installKey
    val supportsSubtitles: Boolean get() = manifest.resources.any { it.equals("subtitles", ignoreCase = true) }
    val supportsStreams: Boolean get() = manifest.resources.any { it.equals("stream", ignoreCase = true) }
}

@Immutable
data class ParsedStream(
    val id: String,
    val addonName: String,
    val title: String,
    val subtitle: String,
    val url: String?,
    val externalUrl: String?,
    val infoHash: String?,
    val fileIdx: Int?,
    val resolution: String?,
    val codec: String?,
    val audioTags: List<String>,
    val sizeLabel: String?,
    val isHLS: Boolean,
    val isTorrent: Boolean,
    val incompatibilityReason: String?
) {
    val isDirectInAppPlayable: Boolean get() = !url.isNullOrBlank()
    val magnetURL: String? get() = infoHash?.takeIf { it.isNotBlank() }?.let { "magnet:?xt=urn:btih:$it" }
}

@Immutable
data class SubtitleTrackItem(
    val id: String,
    val language: String,
    val url: String,
    val addonName: String,
    val label: String? = null,
    val formatHint: String? = null
)

@Immutable
data class StreamItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val providerName: String,
    val url: String,
    val quality: String = "Auto",
    val isHLS: Boolean = true,
    val isOfflineCached: Boolean = false
)

// MARK: - Library & Saved Items

@Immutable
@Serializable
data class LibraryEntry(
    val mediaId: Int,
    val mediaType: String,
    val title: String,
    val posterPath: String? = null,
    val voteAverage: Double? = null,
    val year: String,
    val isWatchlist: Boolean = false,
    val isFavorite: Boolean = false,
    val isWatched: Boolean = false,
    val personalRating: Int? = null,
    val note: String = "",
    val savedAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val id: String get() = "$mediaType:$mediaId"

    val posterURL: String?
        get() = posterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" }

    fun toMediaItem(): MediaItem = MediaItem(
        id = mediaId,
        title = if (mediaType == "movie") title else null,
        name = if (mediaType == "tv") title else null,
        posterPath = posterPath,
        voteAverage = voteAverage,
        releaseDate = if (mediaType == "movie" && year.isNotEmpty()) "$year-01-01" else null,
        firstAirDate = if (mediaType == "tv" && year.isNotEmpty()) "$year-01-01" else null,
        mediaType = mediaType
    )
}

@Immutable
@Serializable
data class RecentHistoryItem(
    val mediaId: Int,
    val mediaType: String,
    val title: String,
    val posterPath: String? = null,
    val voteAverage: Double? = null,
    val year: String,
    val viewedAtMillis: Long = System.currentTimeMillis()
) {
    val id: String get() = "$mediaType:$mediaId"

    fun toMediaItem(): MediaItem = MediaItem(
        id = mediaId,
        title = if (mediaType == "movie") title else null,
        name = if (mediaType == "tv") title else null,
        posterPath = posterPath,
        voteAverage = voteAverage,
        releaseDate = if (mediaType == "movie" && year.isNotEmpty()) "$year-01-01" else null,
        firstAirDate = if (mediaType == "tv" && year.isNotEmpty()) "$year-01-01" else null,
        mediaType = mediaType
    )
}

// MARK: - Ambient Poster Palette

@Immutable
data class PosterGradientPalette(
    val r1: Float,
    val g1: Float,
    val b1: Float,
    val r2: Float,
    val g2: Float,
    val b2: Float,
    val accentR: Float = 229f / 255f,
    val accentG: Float = 9f / 255f,
    val accentB: Float = 20f / 255f
) {
    val primaryColor: Color get() = Color(r1, g1, b1)
    val secondaryColor: Color get() = Color(r2, g2, b2)
    val accentColor: Color get() = Color(accentR, accentG, accentB)

    companion object {
        val NetflixRedFallback = PosterGradientPalette(
            r1 = 22f / 255f, g1 = 20f / 255f, b1 = 24f / 255f,
            r2 = 12f / 255f, g2 = 12f / 255f, b2 = 16f / 255f
        )
    }
}
