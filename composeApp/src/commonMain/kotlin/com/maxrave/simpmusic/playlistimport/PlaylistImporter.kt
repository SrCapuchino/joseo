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

// Added for Joseo

package com.maxrave.simpmusic.playlistimport

import com.maxrave.domain.data.model.importdata.ImportData
import com.maxrave.domain.data.model.importdata.LinkImportData
import com.maxrave.domain.data.model.importdata.LinkImportPlaylist
import com.maxrave.domain.data.model.importdata.LinkImportSong
import com.maxrave.domain.repository.ImportProgress
import com.maxrave.domain.repository.AccountLikes
import com.maxrave.domain.repository.AccountLikesRepository
import com.maxrave.domain.repository.ImportRepository
import com.maxrave.ktorext.getEngine
import com.maxrave.logger.Logger
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.request
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json

private const val TAG = "PlaylistImporter"
private const val DEEZER_PAGE = 100
private const val MAX_DEEZER_PAGES = 100
private const val REQUEST_TIMEOUT_MS = 25_000L

internal enum class ImportProblem {
    /** Nothing in the text is a list we can read. */
    NOT_A_LIST,

    /** The link is right but the service does not show that list to everybody. */
    NOT_PUBLIC,

    NO_CONNECTION,
}

internal sealed interface ImportStep {
    data object Asking : ImportStep

    data object Reading : ImportStep

    data class Ready(
        val playlists: List<SourcePlaylist>,
    ) : ImportStep

    /** Looking every song up; [total] is 0 until the first answer. */
    data class Searching(
        val done: Int,
        val total: Int,
        /** YouTube asked for a pause; it goes on by itself. */
        val waiting: Boolean = false,
    ) : ImportStep

    data class Done(
        val name: String,
        val found: Int,
        val missing: List<String>,
        /** Songs YouTube would not let us look up now. */
        val unsearched: Int = 0,
        /** Brought over, but perhaps as another recording. */
        val doubtful: List<String> = emptyList(),
        /** Songs added to a playlist that was already here; null when it is new. */
        val added: Int? = null,
        /** Songs newly in Favorites; null when a playlist was made instead. */
        val liked: Int? = null,
    ) : ImportStep

    data class Failed(
        val problem: ImportProblem,
    ) : ImportStep

    /** The account's liked songs, on their way to Favorites. */
    data class Likes(
        val state: AccountLikes,
    ) : ImportStep {
        val running get() = state is AccountLikes.Reading
    }
}

/**
 * Brings playlists over from other services. It reads what the service shows to anybody with the link
 * — no account of either side is used — and hands the songs to the app's own importer, which finds each
 * one on YouTube Music and creates a playlist that lives only here.
 *
 * One for the whole app: a long list goes on while the user does something else.
 */
class PlaylistImporter(
    private val importRepository: ImportRepository,
    private val accountLikes: AccountLikesRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val client by lazy { HttpClient(getEngine()) }
    private var job: Job? = null

    private val _visible = MutableStateFlow(false)
    val visible: StateFlow<Boolean> = _visible.asStateFlow()

    private val _step = MutableStateFlow<ImportStep>(ImportStep.Asking)
    internal val step: StateFlow<ImportStep> = _step.asStateFlow()

    /** Something that goes on with the page closed. */
    private val working: Boolean
        get() = _step.value.let { it is ImportStep.Searching || (it as? ImportStep.Likes)?.running == true }

    fun open() {
        _visible.value = true
    }

    /** Opens on what another app shared, when it is a list from one of the services; false otherwise. */
    fun openShared(text: String): Boolean {
        if (PlaylistLink.find(text) == null) return false
        // One already running is worth more than the new one: the page shows it instead.
        if (!working) read(text, "")
        _visible.value = true
        return true
    }

    /** Opens on a file another app handed over; [load] reads it. */
    fun openFile(load: suspend () -> String) {
        if (!working) read("", load)
        _visible.value = true
    }

    /** Hides the page. A search under way goes on; anything else starts over next time. */
    fun hide() {
        _visible.value = false
        if (!working) reset()
    }

    fun reset() {
        job?.cancel()
        _step.value = ImportStep.Asking
    }

    /** [text] is a link, or the songs themselves; [name] is for songs that come with no playlist name. */
    internal fun read(
        text: String,
        name: String,
    ) = read(name) { text }

    private fun read(
        name: String,
        load: suspend () -> String,
    ) {
        job?.cancel()
        _step.value = ImportStep.Reading
        job =
            scope.launch {
                _step.value =
                    try {
                        val text = load()
                        val shared = readSharedPlaylists(text)
                        // A song title in a shared file could look like a link.
                        val link = if (shared == null) PlaylistLink.find(text) else null
                        val lists = shared ?: if (link != null) listOfNotNull(fetch(link)) else parsePlaylistText(text, name)
                        val filled = lists.filter { it.songs.isNotEmpty() }
                        when {
                            filled.isNotEmpty() -> ImportStep.Ready(filled)
                            link != null -> ImportStep.Failed(ImportProblem.NOT_PUBLIC)
                            else -> ImportStep.Failed(ImportProblem.NOT_A_LIST)
                        }
                    } catch (e: NotAListException) {
                        ImportStep.Failed(ImportProblem.NOT_A_LIST)
                    } catch (e: Exception) {
                        // A timeout is a CancellationException too, and that one is ours to report.
                        if (e is CancellationException && e !is TimeoutCancellationException) throw e
                        Logger.w(TAG, "Reading the list failed: ${e::class.simpleName}")
                        ImportStep.Failed(ImportProblem.NO_CONNECTION)
                    }
            }
    }

    /** Likes every song the user likes on YouTube Music. No playlist is made. */
    internal fun bringLikes() {
        job?.cancel()
        job = scope.launch { accountLikes.bring().collect { _step.value = ImportStep.Likes(it) } }
    }

    internal fun fail(problem: ImportProblem) {
        job?.cancel()
        _step.value = ImportStep.Failed(problem)
    }

    /** Looks the songs up and saves the lists, or likes their songs. [name] renames a single list. */
    internal fun start(
        playlists: List<SourcePlaylist>,
        name: String,
        toLikes: Boolean = false,
    ) {
        val named = if (playlists.size == 1 && name.isNotBlank()) listOf(playlists.single().copy(name = name.trim())) else playlists
        val label = named.singleOrNull()?.name.orEmpty()
        job?.cancel()
        _step.value = ImportStep.Searching(0, named.sumOf { it.songs.size })
        job =
            scope.launch {
                importRepository.import(named.toImportFile(), "", toLikes).collect { progress ->
                    when (progress) {
                        is ImportProgress.Matching -> _step.value = ImportStep.Searching(progress.processed, progress.total, progress.waiting)
                        is ImportProgress.Success ->
                            _step.value = progress.result.run { ImportStep.Done(label, songsImported, missing, unsearched, doubtful, added, liked) }
                        // Only when every single search failed.
                        is ImportProgress.Error -> _step.value = ImportStep.Failed(ImportProblem.NO_CONNECTION)
                        else -> Unit
                    }
                }
            }
    }

    private suspend fun fetch(link: PlaylistLink): SourcePlaylist? =
        when (link) {
            is PlaylistLink.Spotify -> page("https://open.spotify.com/embed/${if (link.album) "album" else "playlist"}/${link.id}")?.let(::parseSpotifyEmbed)
            is PlaylistLink.Deezer -> fetchDeezer(link)
            is PlaylistLink.DeezerLoved ->
                page("https://api.deezer.com/user/${link.user}/playlists?limit=$DEEZER_PAGE")?.let(::parseDeezerLoved)?.let { fetchDeezer(PlaylistLink.Deezer(album = false, id = it)) }
            is PlaylistLink.Apple -> page(link.url)?.let(::parseApplePage)
            is PlaylistLink.Short -> {
                val response = request(link.url)
                val target = PlaylistLink.find(response.request.url.toString()) ?: PlaylistLink.find(response.bodyAsText())
                if (target == null || target is PlaylistLink.Short) throw NotAListException()
                fetch(target)
            }
        }

    private suspend fun fetchDeezer(link: PlaylistLink.Deezer): SourcePlaylist? {
        val base = "https://api.deezer.com/${if (link.album) "album" else "playlist"}/${link.id}"
        val header = page(base)?.let(::parseDeezerHeader) ?: return null
        val songs = mutableListOf<SourceSong>()
        for (index in 0 until MAX_DEEZER_PAGES) {
            val more = page("$base/tracks?limit=$DEEZER_PAGE&index=${index * DEEZER_PAGE}")?.let(::parseDeezerSongs) ?: break
            songs += more
            if (more.isEmpty() || (index + 1) * DEEZER_PAGE >= header.size) break
        }
        // Deezer lists favourites from the oldest on, and Joseo shows the newest first.
        if (header.loved) songs.reverse()
        return SourcePlaylist(
            loved = header.loved,
            name = header.name,
            songs = songs.map { if (it.artists.isEmpty()) it.copy(artists = listOfNotNull(header.artist)) else it },
            cover = header.cover,
            // Songs gone from Deezer still count there, so only a real gap is worth a warning.
            partial = songs.size < header.size * 9 / 10,
        )
    }

    /** The body, or null when the service says there is nothing to see there. */
    private suspend fun page(url: String): String? {
        val response = request(url)
        if (response.status == HttpStatusCode.NotFound || response.status == HttpStatusCode.Forbidden) return null
        check(response.status.isSuccess()) { "HTTP ${response.status.value}" }
        return response.bodyAsText()
    }

    private suspend fun request(url: String): HttpResponse =
        withTimeout(REQUEST_TIMEOUT_MS) {
            client.get(url) {
                header(HttpHeaders.UserAgent, "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0 Mobile Safari/537.36")
                header(HttpHeaders.AcceptLanguage, "es-ES,es;q=0.9,en;q=0.8")
            }
        }

    private class NotAListException : Exception()
}

/** What the app's importer takes: the very songs when another Joseo sent them, otherwise songs to look up. */
private fun List<SourcePlaylist>.toImportFile(): String {
    val exact = mapNotNull { list -> list.exact?.let { data -> data.copy(playlists = data.playlists.map { it.copy(title = list.name) }) } }
    if (exact.size != size) return Json.encodeToString(LinkImportData.serializer(), toImportData())
    val whole = ImportData(songs = exact.flatMap { it.songs }.distinctBy { it.videoId }, playlists = exact.flatMap { it.playlists })
    return Json.encodeToString(ImportData.serializer(), whole)
}

/** The shape the app's importer reads. A key only ties a list to its songs, so the position will do. */
internal fun List<SourcePlaylist>.toImportData(): LinkImportData {
    val keyed = mapIndexed { p, list -> list to list.songs.mapIndexed { s, song -> "$p:$s" to song } }
    return LinkImportData(
        songs =
            keyed.flatMap { (_, songs) ->
                songs.map { (key, song) ->
                    LinkImportSong(key = key, title = song.title, artistName = song.artists, albumName = song.album, durationSeconds = song.seconds)
                }
            },
        playlists = keyed.map { (list, songs) -> LinkImportPlaylist(title = list.name, thumbnail = list.cover, keys = songs.map { it.first }) },
    )
}
