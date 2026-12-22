/*
 * SimpMusic - https://github.com/maxrave-dev/SimpMusic
 * Copyright (C) 2023-present maxrave-dev and contributors
 *
 * Licensed under the GNU General Public License v3.0 with additional terms
 * under section 7 (see the LICENSE file). In short:
 * - Do not use this code in closed-source or non-GPL software. Any software
 *   that includes it and is distributed must be released, with its full
 *   source code, under the GPL v3.
 * - Keep this notice intact and show "Based on SimpMusic by maxrave-dev"
 *   in the app's About or Credits screen.
 * - Give modified versions a different name, application ID and icon, and do
 *   not use the SimpMusic name or logo.
 * - Do not use this code to train, fine-tune or evaluate AI models.
 *
 * Violations will be reported, including DMCA takedown notices to the
 * hosting service or app store.
 */

package com.maxrave.simpmusic.utils

import coil3.intercept.Interceptor
import coil3.request.CachePolicy
import coil3.request.ImageResult
import coil3.request.SuccessResult
import coil3.size.Dimension
import com.maxrave.data.network.isOnMeteredNetwork
import com.maxrave.domain.repository.SongRepository
import com.maxrave.domain.utils.trackMatchScore
import com.maxrave.ktorext.getEngine
import com.maxrave.logger.Logger
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.koin.mp.KoinPlatform
import kotlin.concurrent.Volatile

// Added for Musiquita: album covers instead of YouTube's pictures.

const val MUSIQUITA_COVERS_KEY = "musiquita_covers"

/** What a cover is looked up by. */
internal data class CoverQuery(
    val title: String,
    val artists: List<String>,
)

/**
 * The real cover of a song YouTube only has a video thumbnail for, found on Deezer's public search
 * (no key) by title and artist. A song Deezer does not have keeps YouTube's picture.
 */
object CoverArt {
    /** "Album covers" in Settings, kept current by App. */
    @Volatile
    var enabled = true

    private const val TAG = "CoverArt"
    private const val MAX_HINTS = 500

    private val json = Json { ignoreUnknownKeys = true }
    private val client by lazy { HttpClient(getEngine()) }

    // Deezer allows 50 requests every 5 seconds per address.
    private val requests = Semaphore(3)
    private val lock = Mutex()
    private val hints = LinkedHashMap<String, CoverQuery>()
    private val found = HashMap<String, String?>()

    /** Names a song on screen that may not be stored yet, such as a search result. Called while composing. */
    fun hint(
        videoId: String,
        title: String,
        artists: List<String>,
    ) {
        // Best effort: a lookup holding the lock only means this one is offered again on the next row.
        if (!lock.tryLock()) return
        try {
            if (hints.containsKey(videoId)) return
            if (hints.size >= MAX_HINTS) hints.remove(hints.keys.first())
            hints[videoId] = CoverQuery(title, artists)
        } finally {
            lock.unlock()
        }
    }

    /** Deezer's cover for [videoId], or null when there is none or it could not be asked. */
    internal suspend fun find(videoId: String): String? {
        val hint =
            lock.withLock {
                if (found.containsKey(videoId)) return found[videoId]
                hints[videoId]
            }
        val query = hint ?: storedQuery(videoId) ?: return null
        val answer = requests.withPermit { search(query) } ?: return null
        lock.withLock { found[videoId] = answer.url }
        return answer.url
    }

    private suspend fun storedQuery(videoId: String): CoverQuery? =
        try {
            KoinPlatform
                .getKoin()
                .get<SongRepository>()
                .getSongById(videoId)
                .firstOrNull()
                ?.let { CoverQuery(it.title, it.artistName.orEmpty()) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

    /** [url] is null when Deezer answered and has no match, which is remembered; a failed request is not. */
    private class Answer(
        val url: String?,
    )

    private suspend fun search(query: CoverQuery): Answer? {
        val candidates = coverQueries(query)
        if (candidates.isEmpty()) return Answer(null)
        for (candidate in candidates) {
            val body =
                try {
                    withTimeoutOrNull(8_000) {
                        val response =
                            client.get("https://api.deezer.com/search") {
                                parameter("q", (listOf(candidate.title) + candidate.artists.take(1)).joinToString(" "))
                                parameter("limit", 8)
                            }
                        if (response.status.isSuccess()) response.bodyAsText() else null
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.d(TAG, "Cover lookup failed: ${e::class.simpleName}")
                    null
                } ?: return null
            val results = deezerTracks(body) ?: return null
            pickCover(candidate, results)?.let { return Answer(it) }
        }
        return Answer(null)
    }

    /** Null when the body is not a list of results, as when Deezer refuses for asking too often. */
    private fun deezerTracks(body: String): List<DeezerTrack>? =
        runCatching {
            val data = json.parseToJsonElement(body).jsonObject["data"] as? JsonArray ?: return null
            data.mapNotNull { element ->
                val track = element as? JsonObject ?: return@mapNotNull null
                DeezerTrack(
                    title = track.text("title") ?: return@mapNotNull null,
                    artist = (track["artist"] as? JsonObject)?.text("name") ?: return@mapNotNull null,
                    cover = (track["album"] as? JsonObject)?.text("cover_xl") ?: return@mapNotNull null,
                )
            }
        }.getOrNull()

    private fun JsonObject.text(key: String): String? = runCatching { get(key)?.jsonPrimitive?.contentOrNull }.getOrNull()?.takeIf { it.isNotBlank() }
}

internal data class DeezerTrack(
    val title: String,
    val artist: String,
    val cover: String,
)

/** The cover of the result that names the same recording best; Deezer's own order breaks ties. */
internal fun pickCover(
    query: CoverQuery,
    results: List<DeezerTrack>,
): String? =
    results
        .map { it to trackMatchScore(query.title, query.artists, it.title, listOf(it.artist)) }
        .filter { it.second > 0f }
        .maxByOrNull { it.second }
        ?.first
        ?.cover

private val DECORATION =
    Regex(
        """\s*[(\[][^)\]]*\b(official|oficial|video|vídeo|videoclip|audio|lyrics?|letra|visuali[sz]er|mv|hd|hq|4k|remaster(ed)?|explicit)\b[^)\]]*[)\]]""",
        RegexOption.IGNORE_CASE,
    )
private val FEATURING = Regex("""\s*[(\[]?\b(feat|ft)\b\.?.*$""", RegexOption.IGNORE_CASE)
private val ARTIST_TITLE = Regex("""^(.+?)\s+[-–—]\s+(.+)$""")

/**
 * The ways to ask for a song, most trustworthy first. Videos are often titled "Artist - Title (Official
 * Video)" and credited to a channel, so the title itself names the artist better than the credit does.
 */
internal fun coverQueries(query: CoverQuery): List<CoverQuery> {
    val title = query.title.replace(DECORATION, "").replace(FEATURING, "").trim()
    if (title.isEmpty()) return emptyList()
    val artists = query.artists.map { it.removeSuffix(" - Topic").replace(Regex("VEVO$"), "").trim() }.filter { it.isNotEmpty() }
    val split = ARTIST_TITLE.find(title)?.let { CoverQuery(it.groupValues[2].trim(), listOf(it.groupValues[1].trim())) }
    // Without an artist any song of that name would match.
    val credited = CoverQuery(title, artists).takeIf { artists.isNotEmpty() }
    return listOfNotNull(split, credited)
}

private val VIDEO_THUMBNAIL = Regex("""^https?://(?:i\d?\.ytimg\.com|img\.youtube\.com)/vi(?:_webp)?/([A-Za-z0-9_-]{11})/""")

/** The video a thumbnail belongs to, or null when [url] is not a video thumbnail. */
internal fun videoIdOfThumbnail(url: String): String? = VIDEO_THUMBNAIL.find(url)?.groupValues?.get(1)

private val SQUARE_SIZE = Regex("""=w(\d+)-h(\d+)""")
private val COVER_STEPS = listOf(226, 544, 1200)

/** [url] asking YouTube Music for a cover sharp enough for [px], or null when it already is or carries no square size. */
internal fun sharperCoverUrl(
    url: String,
    px: Int,
): String? {
    val match = SQUARE_SIZE.find(url) ?: return null
    val width = match.groupValues[1].toIntOrNull() ?: return null
    if (match.groupValues[1] != match.groupValues[2] || px <= width * 11 / 10) return null
    val size = COVER_STEPS.firstOrNull { it >= px } ?: COVER_STEPS.last()
    return if (size <= width) null else url.replaceRange(match.range, "=w$size-h$size")
}

/** Deezer serves the same cover at any size through its path. */
internal fun deezerCoverAt(
    url: String,
    px: Int,
): String {
    val size =
        when (px) {
            in 1..250 -> 250
            in 251..500 -> 500
            else -> 1000
        }
    return url.replace("/1000x1000-", "/${size}x$size-")
}

/**
 * Swaps a video thumbnail for the song's album cover, and asks for a sharper copy of a cover drawn
 * bigger than the one YouTube Music hands out. Anything that fails falls back to the picture asked for.
 *
 * A cover is stored under its video's own key, so once found it needs neither Deezer nor a connection.
 */
class CoverArtInterceptor : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        // The player asks with a Uri, the screens with a String.
        val url = chain.request.data.toString()
        if (!CoverArt.enabled || !url.startsWith("http")) return chain.proceed()
        val px =
            maxOf(
                (chain.size.width as? Dimension.Pixels)?.px ?: 0,
                (chain.size.height as? Dimension.Pixels)?.px ?: 0,
            )
        val videoId = videoIdOfThumbnail(url)
        val better = if (videoId != null) albumCover(chain, videoId, px) else sharperCover(chain, url, px)
        return better ?: chain.proceed()
    }

    private suspend fun albumCover(
        chain: Interceptor.Chain,
        videoId: String,
        px: Int,
    ): ImageResult? {
        val request = chain.request
        val key = "cover:$videoId:${if (px in 1..250) 250 else if (px in 251..500) 500 else 1000}"
        val keyed = request.newBuilder().diskCacheKey(key).memoryCacheKey(key)
        val stored = chain.withRequest(keyed.networkCachePolicy(CachePolicy.DISABLED).build()).proceed()
        if (stored is SuccessResult) return stored
        if (!request.networkCachePolicy.readEnabled) return null
        val cover = CoverArt.find(videoId) ?: return null
        val loaded =
            chain
                .withRequest(
                    request
                        .newBuilder()
                        .data(deezerCoverAt(cover, px))
                        .diskCacheKey(key)
                        .memoryCacheKey(key)
                        .build(),
                ).proceed()
        return loaded as? SuccessResult
    }

    private suspend fun sharperCover(
        chain: Interceptor.Chain,
        url: String,
        px: Int,
    ): ImageResult? {
        val request = chain.request
        val sharper = sharperCoverUrl(url, px) ?: return null
        if (SmallerArtwork.enabled && isOnMeteredNetwork()) return null
        // Keys the caller built from the URL have to name the new picture, or it would be stored as the old one.
        val builder = request.newBuilder().data(sharper)
        request.diskCacheKey?.let { builder.diskCacheKey(if (url in it) it.replace(url, sharper) else "$it:$sharper") }
        request.memoryCacheKey?.let { builder.memoryCacheKey(if (url in it) it.replace(url, sharper) else "$it:$sharper") }
        return chain.withRequest(builder.build()).proceed() as? SuccessResult
    }
}
