package com.cinevault.tv.network

import androidx.compose.runtime.Immutable
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.model.InstalledAddon
import com.cinevault.tv.model.MediaType
import com.cinevault.tv.model.ParsedStream
import com.cinevault.tv.model.StremioManifest
import com.cinevault.tv.model.SubtitleTrackItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

@Immutable
data class FetchStreamsResult(
    val streams: List<ParsedStream>,
    val subtitles: List<SubtitleTrackItem>,
    val errors: List<String>
)

@Immutable
data class FetchedManifest(
    val manifestUrl: String,
    val baseUrl: String,
    val manifest: StremioManifest
)

object AddonService {
    private const val ADDON_STREAM_TIMEOUT_MS = 30_000L
    private const val ADDON_SUBTITLE_TIMEOUT_MS = 12_000L
    private const val USER_AGENT = "CineVaultTV/1.0"

    private val LANG_PAIRS = listOf(
        "english" to "English",
        "hindi" to "Hindi",
        "japanese" to "Japanese",
        "tamil" to "Tamil",
        "telugu" to "Telugu",
        "spanish" to "Spanish",
        "french" to "French",
        "korean" to "Korean",
        "dual audio" to "Dual Audio",
        "multi" to "Multi"
    )

    private val SHORT_LANG_REGEXES = listOf(
        Regex("(?<![a-z0-9])eng(?![a-z0-9])") to "English",
        Regex("(?<![a-z0-9])hin(?![a-z0-9])") to "Hindi"
    )

    private val SIZE_REGEX = Regex("\\b\\d+(?:\\.\\d+)?\\s*(?:GiB|GB|MiB|MB)\\b", RegexOption.IGNORE_CASE)

    private val json by lazy {
        Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            isLenient = true
        }
    }

    private val client: OkHttpClient by lazy {
        CineVaultApplication.instance.baseOkHttpClient.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(35, TimeUnit.SECONDS)
            .build()
    }

    private suspend fun <T> executeCancellable(request: Request, block: (Response) -> T): T {
        val call = client.newCall(request)
        val cancelHandle = coroutineContext[Job]?.invokeOnCompletion { cause ->
            if (cause is CancellationException) {
                runCatching { call.cancel() }
            }
        }
        return try {
            call.execute().use(block)
        } catch (e: IOException) {
            coroutineContext.ensureActive()
            throw e
        } finally {
            cancelHandle?.dispose()
        }
    }

    @Serializable
    private data class RawStream(
        val name: String? = null,
        val title: String? = null,
        val description: String? = null,
        val url: String? = null,
        val externalUrl: String? = null,
        val infoHash: String? = null,
        val fileIdx: Int? = null
    )

    @Serializable
    private data class StreamListResponse(val streams: List<RawStream>? = null)

    @Serializable
    private data class RawSubtitle(
        val id: JsonElement? = null,
        val lang: String? = null,
        val url: String? = null,
        val name: String? = null,
        val title: String? = null,
        val label: String? = null,
        val release: String? = null,
        val format: String? = null,
        @SerialName("SubFileName") val subFileName: String? = null
    )

    @Serializable
    private data class SubtitleListResponse(val subtitles: List<RawSubtitle>? = null)

    fun normalizeManifestURL(raw: String): Pair<String, String>? {
        var trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        if (trimmed.lowercase(Locale.US).startsWith("stremio://")) {
            trimmed = "https://" + trimmed.substring("stremio://".length)
        }
        if (!trimmed.lowercase(Locale.US).startsWith("http://") && !trimmed.lowercase(Locale.US).startsWith("https://")) {
            trimmed = "https://$trimmed"
        }

        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (uri.host.isNullOrBlank()) return null

        var clean = trimmed.trimEnd('/')
        if (clean.lowercase(Locale.US).endsWith("/configure")) {
            clean = clean.dropLast("/configure".length).trimEnd('/')
        }
        return if (clean.lowercase(Locale.US).endsWith("/manifest.json")) {
            val base = clean.dropLast("/manifest.json".length)
            clean to base
        } else {
            "$clean/manifest.json" to clean
        }
    }

    suspend fun fetchManifest(rawUrl: String): FetchedManifest = withContext(Dispatchers.IO) {
        val (manifestUrl, baseUrl) = normalizeManifestURL(rawUrl)
            ?: throw IOException("Invalid Stremio addon URL.")

        val req = Request.Builder()
            .url(manifestUrl)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .build()

        executeCancellable(req) { res ->
            if (!res.isSuccessful) {
                throw IOException("Failed to fetch addon manifest.json (HTTP ${res.code}).")
            }
            val body = res.body?.string() ?: throw IOException("Empty manifest response.")
            val manifest = json.decodeFromString<StremioManifest>(body)
            FetchedManifest(manifestUrl = manifestUrl, baseUrl = baseUrl, manifest = manifest)
        }
    }

    suspend fun fetchStreams(
        mediaType: MediaType,
        imdbId: String,
        season: Int?,
        episode: Int?,
        addons: List<InstalledAddon>
    ): FetchStreamsResult = coroutineScope {
        val stremioType = if (mediaType == MediaType.TV) "series" else "movie"
        val mediaId = if (mediaType == MediaType.TV && season != null && episode != null) {
            "$imdbId:$season:$episode"
        } else {
            imdbId
        }
        val encodedId = URLEncoder.encode(mediaId, "UTF-8").replace("+", "%20")

        val enabledAddons = addons.filter { it.enabled }
        val streamAddons = enabledAddons.filter {
            it.supportsStreams &&
                (it.manifest.types.isEmpty() || it.manifest.types.any { t -> t.equals(stremioType, ignoreCase = true) })
        }

        val streamResultsDeferred = streamAddons.mapIndexed { index, addon ->
            async(Dispatchers.IO) {
                val endpoint = "${addon.baseUrl}/stream/$stremioType/$encodedId.json"
                try {
                    withTimeoutOrNull(ADDON_STREAM_TIMEOUT_MS) {
                        val req = Request.Builder()
                            .url(endpoint)
                            .header("Accept", "application/json")
                            .header("User-Agent", USER_AGENT)
                            .build()
                        executeCancellable(req) { res ->
                            if (!res.isSuccessful) {
                                return@executeCancellable Triple(index, emptyList<ParsedStream>(), "${addon.manifest.name}: HTTP ${res.code}")
                            }
                            val body = res.body?.string().orEmpty()
                            val decoded = json.decodeFromString<StreamListResponse>(body)
                            val parsed = decoded.streams.orEmpty().mapIndexed { idx, raw ->
                                parseRawStream(raw, addon.manifest.name, idx)
                            }
                            Triple(index, parsed, null as String?)
                        }
                    } ?: Triple(index, emptyList<ParsedStream>(), "${addon.manifest.name}: Timed out")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val reason = if (e is java.net.SocketTimeoutException || e.cause is java.net.SocketTimeoutException) {
                        "Timed out"
                    } else {
                        e.localizedMessage ?: "Error"
                    }
                    Triple(index, emptyList<ParsedStream>(), "${addon.manifest.name}: $reason")
                }
            }
        }

        val subtitlesDeferred = async {
            fetchSubtitles(
                mediaType = mediaType,
                imdbId = imdbId,
                season = season,
                episode = episode,
                addons = enabledAddons
            )
        }

        val streamResults = streamResultsDeferred.awaitAll().sortedBy { it.first }
        val subtitles = subtitlesDeferred.await()

        val errors = streamResults.mapNotNull { it.third }
        val collectedStreams = streamResults.flatMap { it.second }

        val seenKeys = HashSet<String>()
        val deduped = collectedStreams.filter { item ->
            val key = item.url ?: item.infoHash ?: item.id
            seenKeys.add(key)
        }.sortedWith(
            compareByDescending<ParsedStream> { it.isDirectInAppPlayable }
                .thenBy { it.isTorrent }
        )

        FetchStreamsResult(streams = deduped, subtitles = subtitles, errors = errors)
    }

    suspend fun fetchSubtitles(
        mediaType: MediaType,
        imdbId: String,
        season: Int?,
        episode: Int?,
        addons: List<InstalledAddon>
    ): List<SubtitleTrackItem> = coroutineScope {
        val stremioType = if (mediaType == MediaType.TV) "series" else "movie"
        val mediaId = if (mediaType == MediaType.TV && season != null && episode != null) {
            "$imdbId:$season:$episode"
        } else {
            imdbId
        }
        val encodedId = URLEncoder.encode(mediaId, "UTF-8").replace("+", "%20")

        val subtitleAddons = addons.filter {
            it.enabled &&
                it.supportsSubtitles &&
                (it.manifest.types.isEmpty() || it.manifest.types.any { t -> t.equals(stremioType, ignoreCase = true) })
        }
        if (subtitleAddons.isEmpty()) return@coroutineScope emptyList()

        val subtitleResultsDeferred = subtitleAddons.map { addon ->
            async(Dispatchers.IO) {
                val endpoint = "${addon.baseUrl}/subtitles/$stremioType/$encodedId.json"
                try {
                    withTimeoutOrNull(ADDON_SUBTITLE_TIMEOUT_MS) {
                        val req = Request.Builder()
                            .url(endpoint)
                            .header("Accept", "application/json")
                            .header("User-Agent", USER_AGENT)
                            .build()
                        executeCancellable(req) { res ->
                            if (!res.isSuccessful) return@executeCancellable emptyList<SubtitleTrackItem>()
                            val body = res.body?.string().orEmpty()
                            if (body.isBlank()) return@executeCancellable emptyList<SubtitleTrackItem>()
                            val decoded = json.decodeFromString<SubtitleListResponse>(body)
                            decoded.subtitles.orEmpty().mapIndexedNotNull { idx, raw ->
                                val rawSubUrl = raw.url?.trim()?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
                                val resolvedUrl = resolveSubtitleUrl(addon.baseUrl, rawSubUrl)
                                val rawId = (raw.id as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                                val displayDetail = listOf(
                                    raw.label,
                                    raw.title,
                                    raw.name,
                                    raw.subFileName,
                                    raw.release
                                ).firstOrNull { !it.isNullOrBlank() }?.trim()
                                val fmt = raw.format?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotEmpty() }
                                    ?: inferSubtitleFormat(resolvedUrl, displayDetail)
                                val rawLang = raw.lang?.trim()?.takeIf { it.isNotBlank() } ?: "und"
                                SubtitleTrackItem(
                                    id = rawId ?: "${addon.installKey}-$idx-$rawLang",
                                    language = rawLang,
                                    url = resolvedUrl,
                                    addonName = addon.manifest.name,
                                    label = displayDetail,
                                    formatHint = fmt
                                )
                            }
                        }
                    } ?: emptyList()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    emptyList()
                }
            }
        }

        val seenUrls = HashSet<String>()
        subtitleResultsDeferred.awaitAll()
            .flatten()
            .filter { seenUrls.add(it.url) }
    }

    private fun resolveSubtitleUrl(baseUrl: String, rawUrl: String): String {
        val lower = rawUrl.lowercase(Locale.US)
        if (lower.startsWith("http://") || lower.startsWith("https://")) return rawUrl
        return runCatching {
            URI(baseUrl.trimEnd('/') + "/").resolve(rawUrl).toString()
        }.getOrDefault(rawUrl)
    }

    private fun inferSubtitleFormat(url: String, label: String?): String? {
        val combined = "${url.substringBefore('?')} ${label.orEmpty()}".lowercase(Locale.US)
        return when {
            combined.contains(".vtt") -> "vtt"
            combined.contains(".ass") -> "ass"
            combined.contains(".ssa") -> "ssa"
            combined.contains(".srt") -> "srt"
            else -> null
        }
    }

    private fun parseRawStream(raw: RawStream, addonName: String, index: Int): ParsedStream {
        val primaryTitle = raw.name?.trim()?.takeIf { it.isNotEmpty() } ?: addonName
        val detailText = (raw.title ?: raw.description ?: "").trim()
        val combined = "$primaryTitle $detailText ${raw.url.orEmpty()}"
        val lower = combined.lowercase()

        val streamUrl = raw.url?.trim()?.takeIf { it.isNotBlank() }
        val extUrl = raw.externalUrl?.trim()?.takeIf { it.isNotBlank() }
        val isTorrent = streamUrl == null && !raw.infoHash.isNullOrBlank()
        val isHLS = lower.contains(".m3u8")

        val reason = when {
            streamUrl != null -> null
            isTorrent -> "P2P BitTorrent source — requires Debrid HTTP stream for ExoPlayer"
            else -> "External link only"
        }

        val resolution = when {
            lower.contains("2160p") || lower.contains("4k") || lower.contains("uhd") -> "4K"
            lower.contains("1080p") -> "1080p"
            lower.contains("720p") -> "720p"
            lower.contains("480p") -> "480p"
            else -> null
        }

        val codec = when {
            lower.contains("x265") || lower.contains("hevc") || lower.contains("h.265") -> "HEVC"
            lower.contains("x264") || lower.contains("h.264") || lower.contains("avc") -> "H.264"
            lower.contains("av1") -> "AV1"
            else -> null
        }

        val audioTags = mutableListOf<String>()
        for ((needle, label) in LANG_PAIRS) {
            if (lower.contains(needle) && !audioTags.contains(label)) {
                audioTags.add(label)
            }
        }
        for ((regex, label) in SHORT_LANG_REGEXES) {
            if (!audioTags.contains(label) && regex.containsMatchIn(lower)) {
                audioTags.add(label)
            }
        }

        val sizeLabel = SIZE_REGEX.find(combined)?.value

        return ParsedStream(
            id = "$addonName-$index-${raw.url ?: raw.infoHash ?: UUID.randomUUID()}",
            addonName = addonName,
            title = primaryTitle,
            subtitle = detailText.ifEmpty { addonName },
            url = streamUrl,
            externalUrl = extUrl,
            infoHash = raw.infoHash,
            fileIdx = raw.fileIdx,
            resolution = resolution,
            codec = codec,
            audioTags = audioTags,
            sizeLabel = sizeLabel,
            isHLS = isHLS,
            isTorrent = isTorrent,
            incompatibilityReason = reason
        )
    }
}
