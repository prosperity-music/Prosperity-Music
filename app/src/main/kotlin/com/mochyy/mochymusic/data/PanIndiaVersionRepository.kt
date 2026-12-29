package com.mochyy.mochymusic.data

import android.content.Context
import com.mochyy.mochymusic.backend.CatalogBackend
import com.mochyy.mochymusic.models.MediaMetadata
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonTransformingSerializer
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

@Serializable
data class PanIndiaBundle(
    val version: Int = 1,
    val count: Int = 0,
    val movies: List<PanIndiaMovie> = emptyList(),
)

@Serializable
data class PanIndiaTvWideEntry(
    val url: String = "",
    val position: String = "center",
)

@Serializable
data class PanIndiaArtwork(
    @SerialName("tv_wide_url") val tvWideUrl: String = "",
    @SerialName("tv_position") val tvPosition: String = "center",
    @SerialName("tv_wide_by_lang") val tvWideByLang: Map<String, PanIndiaTvWideEntry> = emptyMap(),
    @SerialName("phone_cover_url") val phoneCoverUrl: String = "",
    @SerialName("phone_covers_by_lang") val phoneCoversByLang: Map<String, String> = emptyMap(),
)

@Serializable
data class PanIndiaMovie(
    val movie: String = "",
    @SerialName("movie_slug") val movieSlug: String = "",
    val year: Int = 0,
    @SerialName("music_director") val musicDirector: String = "",
    val languages: List<String> = emptyList(),
    val artwork: PanIndiaArtwork? = null,
    @Serializable(with = FlexibleSongListSerializer::class)
    val songs: List<PanIndiaSong> = emptyList(),
)

private object FlexibleSongListSerializer :
    JsonTransformingSerializer<List<PanIndiaSong>>(ListSerializer(PanIndiaSong.serializer())) {
    override fun transformDeserialize(element: JsonElement): JsonElement =
        if (element is JsonObject) JsonArray(element.values.toList()) else element
}

@Serializable
data class PanIndiaSong(
    val slug: String = "",
    @SerialName("canonical_title") val canonicalTitle: String = "",
    @SerialName("approx_duration_sec") val approxDurationSec: Int = 0,
    @SerialName("tv_wide_url") val tvWideUrl: String = "",
    @SerialName("tv_position") val tvPosition: String = "center",
    val versions: Map<String, PanIndiaVersionEntry> = emptyMap(),
)

@Serializable
data class PanIndiaVersionEntry(
    val title: String = "",
    val id: String = "",
    @SerialName("yt_id") val ytId: String = "",
    @SerialName("alt_ids") val altIds: List<String> = emptyList(),
    @SerialName("alt_yt_ids") val altYtIds: List<String> = emptyList(),
    @SerialName("duration_sec") val durationSec: Int = 0,
    val singers: String = "",
    val album: String = "",
    @SerialName("cover_url") val coverUrl: String = "",
)

data class TvWideArtwork(
    val url: String,
    val position: String, // "left", "right", or "center"
)

data class SongLanguageVersion(
    val languageKey: String,
    val languageLabel: String,
    val title: String,
    val jioSaavnId: String,
    val ytId: String = "",
    val durationSec: Int,
    val durationText: String,
    val singers: String,
    val album: String,
    val coverUrl: String = "",
    val isCurrent: Boolean,
)

data class ResolvedSongVersions(
    val movieTitle: String,
    val movieSlug: String,
    val year: Int,
    val musicDirector: String,
    val canonicalTitle: String,
    val activeLanguageKey: String?,
    val tvArtwork: TvWideArtwork? = null,
    val phoneCoverUrl: String = "",
    val versions: List<SongLanguageVersion>,
)

/**
 * Fetches and caches the Pan-India song version bundle (db.min.json) with ETag
 * conditional requests and matches tracks across languages.
 */
object PanIndiaVersionRepository {
    private const val RAW_BUNDLE_URL =
        "https://raw.githubusercontent.com/prosperity-music/localised-soundtracks/main/db.min.json"
    private const val CDN_BUNDLE_URL =
        "https://cdn.jsdelivr.net/gh/prosperity-music/localised-soundtracks@main/db.min.json"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val loadMutex = Mutex()
    private val refreshMutex = Mutex()
    private val bgScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val validLanguages = setOf(
        "hindi", "telugu", "tamil", "kannada", "malayalam",
        "marathi", "bengali", "punjabi", "english", "bhojpuri", "gujarati", "odia",
    )

    private class LoadedIndex(
        val movies: List<PanIndiaMovie>,
        val bySongId: Map<String, Pair<PanIndiaMovie, PanIndiaSong>>,
        val byYtId: Map<String, Pair<PanIndiaMovie, PanIndiaSong>>,
        val byMovieSlug: Map<String, PanIndiaMovie>,
    )

    @Volatile
    private var cachedIndex: LoadedIndex? = null

    @Volatile
    private var networkCheckedThisSession: Boolean = false

    private val trackResultCache = HashMap<String, ResolvedSongVersions?>()

    private fun cacheDir(context: Context): File = File(context.cacheDir, "pan_india_cache")
    private fun bundleFile(context: Context): File = File(cacheDir(context), "db.min.json")
    private fun etagFile(context: Context): File = File(cacheDir(context), "db.etag")

    private fun readDiskCache(context: Context): String? = runCatching {
        val f = bundleFile(context)
        if (f.exists()) f.readText() else null
    }.getOrNull()

    private fun readDiskEtag(context: Context): String? = runCatching {
        val f = etagFile(context)
        if (f.exists()) f.readText().trim().takeIf { it.isNotEmpty() } else null
    }.getOrNull()

    private fun writeDiskCache(context: Context, rawJson: String, etag: String?) {
        runCatching {
            val dir = cacheDir(context)
            if (!dir.exists()) dir.mkdirs()
            bundleFile(context).writeText(rawJson)
            if (!etag.isNullOrBlank()) {
                etagFile(context).writeText(etag.trim())
            }
        }
    }

    private fun parseAndIndex(rawJson: String): LoadedIndex? = runCatching {
        val bundle = json.decodeFromString<PanIndiaBundle>(rawJson)
        if (bundle.movies.isEmpty()) return null
        val bySongId = HashMap<String, Pair<PanIndiaMovie, PanIndiaSong>>(4096)
        val byYtId = HashMap<String, Pair<PanIndiaMovie, PanIndiaSong>>(4096)
        val byMovieSlug = HashMap<String, PanIndiaMovie>(1024)

        for (movie in bundle.movies) {
            val normalizedSlug = movie.movieSlug.ifBlank { toMovieSlug(movie.movie) }
            if (normalizedSlug.isNotBlank() && normalizedSlug !in byMovieSlug) {
                byMovieSlug[normalizedSlug] = movie
            }
            val titleSlug = toMovieSlug(movie.movie)
            if (titleSlug.isNotBlank() && titleSlug !in byMovieSlug) {
                byMovieSlug[titleSlug] = movie
            }
            for (song in movie.songs) {
                for ((lang, ver) in song.versions) {
                    if (lang.lowercase() !in validLanguages) continue
                    if (ver.id.isNotBlank()) bySongId[ver.id.trim()] = movie to song
                    for (alt in ver.altIds) {
                        if (alt.isNotBlank()) bySongId[alt.trim()] = movie to song
                    }
                    if (ver.ytId.isNotBlank()) byYtId[ver.ytId.trim()] = movie to song
                    for (altYt in ver.altYtIds) {
                        if (altYt.isNotBlank()) byYtId[altYt.trim()] = movie to song
                    }
                }
            }
        }
        LoadedIndex(movies = bundle.movies, bySongId = bySongId, byYtId = byYtId, byMovieSlug = byMovieSlug)
    }.getOrNull()

    private suspend fun ensureLoaded(context: Context): LoadedIndex? = withContext(Dispatchers.IO) {
        cachedIndex?.let { current ->
            if (!networkCheckedThisSession) {
                bgScope.launch { refreshFromNetwork(context) }
            }
            return@withContext current
        }

        loadMutex.withLock {
            if (cachedIndex == null) {
                readDiskCache(context)?.let { diskJson ->
                    parseAndIndex(diskJson)?.let { parsed -> cachedIndex = parsed }
                }
            }
            if (cachedIndex != null) {
                if (!networkCheckedThisSession) {
                    bgScope.launch { refreshFromNetwork(context) }
                }
                return@withContext cachedIndex
            }
        }

        refreshFromNetwork(context)
        cachedIndex
    }

    private suspend fun refreshFromNetwork(context: Context) = refreshMutex.withLock {
        if (networkCheckedThisSession && cachedIndex != null) return@withLock
        val savedEtag = if (cachedIndex != null) readDiskEtag(context) else null
        val fetched = fetchBundleFromUrl(RAW_BUNDLE_URL, savedEtag)
            ?: if (cachedIndex == null) fetchBundleFromUrl(CDN_BUNDLE_URL, null) else null

        when (fetched) {
            is FetchOutcome.Updated -> {
                parseAndIndex(fetched.body)?.let { parsed ->
                    cachedIndex = parsed
                    synchronized(trackResultCache) { trackResultCache.clear() }
                    writeDiskCache(context, fetched.body, fetched.etag)
                }
                networkCheckedThisSession = true
            }
            FetchOutcome.NotModified -> networkCheckedThisSession = true
            null -> if (cachedIndex != null) networkCheckedThisSession = true
        }
    }

    private sealed interface FetchOutcome {
        data class Updated(val body: String, val etag: String?) : FetchOutcome
        data object NotModified : FetchOutcome
    }

    private fun fetchBundleFromUrl(url: String, etag: String?): FetchOutcome? = runCatching {
        val req = Request.Builder().url(url).apply {
            if (!etag.isNullOrBlank()) header("If-None-Match", etag)
        }.build()
        httpClient.newCall(req).execute().use { resp ->
            when {
                resp.code == 304 -> FetchOutcome.NotModified
                resp.isSuccessful -> {
                    val body = resp.body?.string().orEmpty()
                    if (body.isNotBlank()) FetchOutcome.Updated(body, resp.header("ETag")) else null
                }
                else -> null
            }
        }
    }.getOrNull()

    suspend fun getAllMovies(context: Context): List<PanIndiaMovie> =
        ensureLoaded(context)?.movies.orEmpty()

    suspend fun findVersionsForMedia(context: Context, media: MediaMetadata): ResolvedSongVersions? {
        if (media.id.isBlank()) return null
        synchronized(trackResultCache) {
            if (trackResultCache.containsKey(media.id)) return trackResultCache[media.id]
        }

        val index = ensureLoaded(context) ?: return null
        var match = findMovieAndSong(index, media)
        var albumTitle = media.album?.title.orEmpty()
        var trackTitle = media.title
        var artistText = media.artists.joinToString(", ") { it.name }

        if (match == null && media.id.length >= 6) {
            val info = withContext(Dispatchers.IO) { CatalogBackend.getMediaInfo(media.id).getOrNull() }
            if (info != null) {
                trackTitle = info.title?.ifBlank { trackTitle } ?: trackTitle
                artistText = info.author?.ifBlank { artistText } ?: artistText
                match = findMovieAndSong(
                    index = index,
                    media = media.copy(title = trackTitle),
                )
            }
        }

        val (movie, song) = match ?: return null
        val resolved = buildResolved(
            movie = movie,
            song = song,
            activeSongId = media.id.trim(),
            trackTitle = trackTitle,
            albumTitle = albumTitle,
            artistText = artistText,
            durationSec = media.duration,
        )
        synchronized(trackResultCache) {
            trackResultCache[media.id] = resolved
        }
        return resolved
    }

    /** Pre-warm db.min.json index in background so first-frame lookups hit memory cache. */
    fun warmUp(context: Context) {
        if (cachedIndex != null) return
        bgScope.launch { runCatching { ensureLoaded(context) } }
    }

    /** Synchronous in-memory lookup for already-indexed DB song versions (zero I/O). */
    fun findVersionsCached(media: MediaMetadata): ResolvedSongVersions? {
        synchronized(trackResultCache) {
            if (trackResultCache.containsKey(media.id)) {
                return trackResultCache[media.id]
            }
        }
        val index = cachedIndex ?: return null
        val (movie, song) = findMovieAndSong(index, media) ?: return null
        val resolved = buildResolved(
            movie = movie,
            song = song,
            activeSongId = media.id.trim(),
            trackTitle = media.title.trim(),
            albumTitle = media.album?.title.orEmpty().trim(),
            artistText = media.artists.joinToString(" ") { it.name },
            durationSec = media.duration,
        )
        synchronized(trackResultCache) {
            trackResultCache[media.id] = resolved
        }
        return resolved
    }

    fun findPhoneCoverCached(media: MediaMetadata): String? =
        findVersionsCached(media)?.phoneCoverUrl?.takeIf { it.isNotBlank() }

    fun findPhoneCoverCached(mediaId: String, title: String, album: String = "", artistText: String = ""): String? {
        synchronized(trackResultCache) {
            trackResultCache[mediaId]?.let { return it.phoneCoverUrl.takeIf { u -> u.isNotBlank() } }
        }
        val index = cachedIndex ?: return null
        val (movie, song) = findMovieAndSong(index, mediaId, title, album, -1) ?: return null
        val resolved = buildResolved(
            movie = movie,
            song = song,
            activeSongId = mediaId.trim(),
            trackTitle = title.trim(),
            albumTitle = album.trim(),
            artistText = artistText,
            durationSec = -1,
        )
        synchronized(trackResultCache) {
            trackResultCache[mediaId] = resolved
        }
        return resolved?.phoneCoverUrl?.takeIf { it.isNotBlank() }
    }

    /** Query TV wide poster URL and focal alignment ("left" | "right" | "center"). */
    suspend fun queryTvWideArtwork(context: Context, media: MediaMetadata): TvWideArtwork? =
        findVersionsForMedia(context, media)?.tvArtwork

    /** Query Phone cover URL for a specific language (falls back to version/movie phone cover). */
    suspend fun queryPhoneCover(context: Context, media: MediaMetadata, languageKey: String? = null): String? {
        val resolved = findVersionsForMedia(context, media) ?: return null
        if (!languageKey.isNullOrBlank()) {
            resolved.versions.firstOrNull { it.languageKey.equals(languageKey, ignoreCase = true) }
                ?.coverUrl?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return resolved?.phoneCoverUrl?.takeIf { it.isNotBlank() }
    }

    private fun findMovieAndSong(index: LoadedIndex, media: MediaMetadata): Pair<PanIndiaMovie, PanIndiaSong>? =
        findMovieAndSong(index, media.id, media.title, media.album?.title.orEmpty(), media.duration)

    private fun findMovieAndSong(
        index: LoadedIndex,
        rawId: String,
        rawTitle: String,
        albumHint: String,
        durationSec: Int,
    ): Pair<PanIndiaMovie, PanIndiaSong>? {
        val id = rawId.trim()
        if (id.isNotEmpty()) {
            index.byYtId[id]?.let { return it }
            index.bySongId[id]?.let { return it }
        }

        val movieCandidates = buildList {
            val fromTitle = extractFromMovie(rawTitle)
            if (fromTitle.isNotBlank()) add(toMovieSlug(fromTitle))
            if (albumHint.isNotBlank()) {
                val full = toMovieSlug(albumHint)
                if (full.isNotBlank()) add(full)
                val beforeColon = toMovieSlug(albumHint.substringBefore(":"))
                if (beforeColon.isNotBlank()) add(beforeColon)
                val beforeDash = toMovieSlug(albumHint.substringBefore(" - "))
                if (beforeDash.isNotBlank()) add(beforeDash)
            }
        }.distinct()

        for (slug in movieCandidates) {
            val movie = index.byMovieSlug[slug] ?: continue
            val matchedSong = matchSongInMovie(movie, rawTitle, durationSec) ?: continue
            return movie to matchedSong
        }
        return null
    }

    private fun matchSongInMovie(movie: PanIndiaMovie, rawTitle: String, durationSec: Int): PanIndiaSong? {
        val cleanTitle = cleanSongTitle(rawTitle)
        val targetSlug = toSongSlug(cleanTitle)
        if (targetSlug.isBlank()) return null

        for (song in movie.songs) {
            if (song.slug == targetSlug) return song
            if (toSongSlug(song.canonicalTitle) == targetSlug) return song
            if (song.versions.values.any { toSongSlug(it.title) == targetSlug }) return song
        }

        val targetTokens = targetSlug.split("_").filter { it.length >= 2 }.toSet()
        if (targetTokens.isEmpty()) return null

        var best: PanIndiaSong? = null
        var bestScore = 0.0
        for (song in movie.songs) {
            val candidateSlugs = listOf(song.slug, toSongSlug(song.canonicalTitle)) +
                song.versions.values.map { toSongSlug(it.title) }
            for (cand in candidateSlugs) {
                val candTokens = cand.split("_").filter { it.length >= 2 }.toSet()
                if (candTokens.isEmpty()) continue
                val overlap = targetTokens.intersect(candTokens).size.toDouble() /
                    maxOf(targetTokens.size, candTokens.size).toDouble()
                if (overlap > bestScore) {
                    bestScore = overlap
                    best = song
                }
            }
        }
        if (best != null && bestScore >= 0.55) {
            if (durationSec > 0 && best.approxDurationSec > 0) {
                val diff = kotlin.math.abs(durationSec - best.approxDurationSec)
                if (diff <= 35) return best
            } else {
                return best
            }
        }
        return null
    }

    private fun buildResolved(
        movie: PanIndiaMovie,
        song: PanIndiaSong,
        activeSongId: String,
        trackTitle: String,
        albumTitle: String,
        artistText: String,
        durationSec: Int,
    ): ResolvedSongVersions? {
        val validEntries = song.versions.entries
            .filter { it.key.lowercase() in validLanguages && (it.value.ytId.isNotBlank() || it.value.id.isNotBlank()) }
            .associate { it.key.lowercase() to it.value }
        if (validEntries.isEmpty()) return null

        val activeLangByYtId = validEntries.entries.firstOrNull { (_, v) ->
            v.ytId.equals(activeSongId, ignoreCase = true) ||
                v.altYtIds.any { it.equals(activeSongId, ignoreCase = true) } ||
                v.id.equals(activeSongId, ignoreCase = true) ||
                v.altIds.any { it.equals(activeSongId, ignoreCase = true) }
        }?.key

        val activeLangByTitle = if (activeLangByYtId == null) {
            val combined = "$trackTitle $albumTitle $artistText".lowercase()
            validEntries.keys.firstOrNull { lk ->
                Regex("""\b${Regex.escape(lk)}\b""").containsMatchIn(combined)
            } ?: run {
                val targetSlug = toSongSlug(cleanSongTitle(trackTitle))
                val matching = validEntries.entries.filter { (_, v) -> toSongSlug(cleanSongTitle(v.title)) == targetSlug }
                if (matching.size == 1) matching.first().key else null
            }
        } else null

        val activeLang = activeLangByYtId ?: activeLangByTitle

        val list = validEntries
            .map { (langKey, entry) ->
                val sec = if (entry.durationSec > 0) entry.durationSec else song.approxDurationSec
                val langPhoneCover = movie.artwork?.phoneCoversByLang?.entries
                    ?.firstOrNull { it.key.equals(langKey, ignoreCase = true) }
                    ?.value
                    ?.takeIf { it.isNotBlank() }
                    ?: movie.artwork?.phoneCoverUrl?.takeIf { it.isNotBlank() }
                    ?: entry.coverUrl
                SongLanguageVersion(
                    languageKey = langKey,
                    languageLabel = langKey.trim().replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() },
                    title = entry.title.ifBlank { song.canonicalTitle },
                    jioSaavnId = entry.id,
                    ytId = entry.ytId,
                    durationSec = sec,
                    durationText = if (sec > 0) "${sec / 60}:${(sec % 60).toString().padStart(2, '0')}" else "",
                    singers = entry.singers,
                    album = entry.album.ifBlank { movie.movie },
                    coverUrl = langPhoneCover,
                    isCurrent = langKey == activeLang,
                )
            }
            .sortedWith(compareByDescending<SongLanguageVersion> { it.isCurrent }.thenBy { languageOrder(it.languageKey) })

        if (list.size <= 1) return null

        val tvArt = run {
            val normPos = { raw: String -> raw.lowercase().takeIf { it == "left" || it == "right" || it == "center" } ?: "center" }
            when {
                song.tvWideUrl.isNotBlank() -> TvWideArtwork(song.tvWideUrl, normPos(song.tvPosition))
                activeLang != null -> {
                    val langEntry = movie.artwork?.tvWideByLang?.entries
                        ?.firstOrNull { it.key.equals(activeLang, ignoreCase = true) }
                        ?.value
                    when {
                        langEntry != null && langEntry.url.isNotBlank() -> TvWideArtwork(langEntry.url, normPos(langEntry.position))
                        !movie.artwork?.tvWideUrl.isNullOrBlank() -> TvWideArtwork(movie.artwork!!.tvWideUrl, normPos(movie.artwork.tvPosition))
                        else -> null
                    }
                }
                !movie.artwork?.tvWideUrl.isNullOrBlank() -> TvWideArtwork(movie.artwork!!.tvWideUrl, normPos(movie.artwork.tvPosition))
                else -> null
            }
        }
        val rawPhoneCover = list.firstOrNull { it.isCurrent }?.coverUrl?.takeIf { it.isNotBlank() }
            ?: movie.artwork?.phoneCoverUrl?.takeIf { it.isNotBlank() }
            ?: list.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl.orEmpty()
        val activePhoneCover = if (rawPhoneCover.contains("image.tmdb.org/t/p/original/")) {
            rawPhoneCover.replace("/t/p/original/", "/t/p/w780/")
        } else rawPhoneCover

        return ResolvedSongVersions(
            movieTitle = movie.movie,
            movieSlug = movie.movieSlug,
            year = movie.year,
            musicDirector = movie.musicDirector,
            canonicalTitle = song.canonicalTitle,
            activeLanguageKey = activeLang,
            tvArtwork = tvArt,
            phoneCoverUrl = activePhoneCover,
            versions = list,
        )
    }

    private fun languageOrder(lang: String): Int = when (lang.lowercase()) {
        "hindi" -> 0
        "telugu" -> 1
        "tamil" -> 2
        "kannada" -> 3
        "malayalam" -> 4
        "marathi" -> 5
        "bengali" -> 6
        "punjabi" -> 7
        "english" -> 8
        else -> 9
    }

    private fun extractFromMovie(raw: String): String {
        val m = Regex("""\(?From\s+["']([^"']+)["']\)?""", RegexOption.IGNORE_CASE).find(raw)
        return m?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }

    private fun cleanSongTitle(raw: String): String {
        var s = unescapeHtml(raw)
        s = s.replace(Regex("""\(?From\s+["'][^"']+["']\)?""", RegexOption.IGNORE_CASE), "")
        s = s.replace(Regex("""\s*[\(\[](?:Telugu|Tamil|Hindi|Kannada|Malayalam|Bengali|Marathi|Punjabi|English|Lyrical|Official|Full\s+Song|Video|Audio|320\s*kbps)[^\)\]]*[\)\]]""", RegexOption.IGNORE_CASE), "")
        return s.trim()
    }

    private fun toMovieSlug(raw: String): String {
        if (raw.isBlank()) return ""
        var s = unescapeHtml(raw)
        val from = extractFromMovie(s)
        if (from.isNotBlank()) s = from
        s = s.replace(
            Regex("""[\(\[](?:Telugu|Tamil|Hindi|Kannada|Malayalam|Bengali|Marathi|Punjabi|English|Original[^)\]]*|OST)[\)\]]""", RegexOption.IGNORE_CASE),
            "",
        )
        s = s.replace(
            Regex("""\b(?:Original Motion Picture Soundtrack|Soundtrack|OST|Single|Album|Audio|Video|BGM|Full Song)\b""", RegexOption.IGNORE_CASE),
            "",
        )
        s = s.replace(Regex("""\bR\.R\.R\.?\b""", RegexOption.IGNORE_CASE), "RRR")
        s = s.replace(Regex("""\bK\.G\.F\.?\b""", RegexOption.IGNORE_CASE), "KGF")
        return s.lowercase()
            .replace(Regex("""[^a-z0-9]+"""), "_")
            .replace(Regex("""_+"""), "_")
            .trim('_')
    }

    private fun toSongSlug(raw: String): String =
        unescapeHtml(raw)
            .lowercase()
            .replace(Regex("""[^a-z0-9]+"""), "_")
            .replace(Regex("""_+"""), "_")
            .trim('_')

    private fun unescapeHtml(raw: String): String = raw
        .replace("&quot;", "\"")
        .replace("&amp;", "&")
        .replace("&#039;", "'")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .trim()
}
