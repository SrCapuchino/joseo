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
package com.maxrave.simpmusic.viewModel

import androidx.lifecycle.viewModelScope
import com.maxrave.common.Config
import com.maxrave.domain.data.entities.AlbumEntity
import com.maxrave.domain.data.entities.DownloadState
import com.maxrave.domain.data.entities.SearchHistory
import com.maxrave.domain.data.entities.SongEntity
import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.domain.data.model.searchResult.albums.AlbumsResult
import com.maxrave.domain.data.model.searchResult.artists.ArtistsResult
import com.maxrave.domain.data.model.searchResult.playlists.PlaylistsResult
import com.maxrave.domain.data.model.searchResult.songs.SongsResult
import com.maxrave.domain.data.model.searchResult.videos.VideosResult
import com.maxrave.domain.data.type.SearchResultType
import com.maxrave.domain.mediaservice.handler.PlaylistType
import com.maxrave.domain.mediaservice.handler.QueueData
import com.maxrave.domain.repository.AlbumRepository
import com.maxrave.domain.repository.AnalyticsRepository
import com.maxrave.domain.repository.ArtistRepository
import com.maxrave.domain.repository.LocalPlaylistRepository
import com.maxrave.domain.repository.PlaylistRepository
import com.maxrave.domain.repository.SearchRepository
import com.maxrave.domain.repository.SongRepository
import com.maxrave.domain.utils.Resource
import com.maxrave.domain.utils.connectArtists
import com.maxrave.simpmusic.ui.component.searchKey
import com.maxrave.simpmusic.viewModel.base.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Added for Joseo: Search. It asks only for what the page on screen shows, shows each part as it
// arrives, and looks through the listener's own library while they type.

/** One kind of result for the current query. */
sealed interface SearchPart {
    data object Loading : SearchPart

    data object Failed : SearchPart

    data class Found(
        val items: List<SearchResultType>,
    ) : SearchPart
}

/** What the "All" page is made of; the other kinds are asked for when their chip is tapped. */
internal val OVERVIEW_PARTS = listOf(SearchType.SONGS, SearchType.ARTISTS, SearchType.ALBUMS, SearchType.PLAYLISTS)

/** The chips, in the order they are shown. */
internal val SEARCH_CHIPS = listOf(SearchType.ALL) + OVERVIEW_PARTS + SearchType.FEATURED_PLAYLISTS + SearchType.PODCASTS + SearchType.VIDEOS

enum class LibraryKind { ARTIST, PLAYLIST, ALBUM, SAVED_PLAYLIST, SONG }

/** Something of the listener's own that Search can find without the network. */
data class LibraryItem(
    val kind: LibraryKind,
    val id: String,
    val title: String,
    val subtitle: String,
    val cover: String?,
    val song: SongEntity? = null,
) {
    internal val titleWords = searchWords(title)
    internal val words = titleWords + searchWords(subtitle)
}

internal fun searchWords(text: String): List<String> = searchKey(text).split(NOT_WORD).filter { it.isNotEmpty() }

private val NOT_WORD = Regex("[^\\p{L}\\p{N}]+")

/**
 * The library items every typed word starts a word of. Titles that begin with what was typed go first,
 * then matches in the title, then those that needed the artist; artists and lists before songs.
 */
internal fun libraryMatches(
    library: List<LibraryItem>,
    query: String,
    limit: Int = 6,
): List<LibraryItem> {
    val typed = searchWords(query)
    if (typed.sumOf { it.length } < 2) return emptyList()
    val start = typed.joinToString(" ")
    return library
        .filter { item -> typed.all { word -> item.words.any { it.startsWith(word) } } }
        .sortedWith(
            compareBy(
                { item ->
                    when {
                        item.titleWords.joinToString(" ").startsWith(start) -> 0
                        typed.all { word -> item.titleWords.any { it.startsWith(word) } } -> 1
                        else -> 2
                    }
                },
                { it.kind },
            ),
        ).take(limit)
}

/** The artist when the query is their name (or most of it), otherwise the first song. */
internal fun topResult(
    query: String,
    songs: List<SearchResultType>,
    artists: List<SearchResultType>,
): SearchResultType? {
    val typed = searchWords(query).joinToString(" ")
    val names = artists.filterIsInstance<ArtistsResult>()
    return names.firstOrNull { searchWords(it.artist).joinToString(" ") == typed }
        ?: names.firstOrNull()?.takeIf { typed.length >= 4 && searchWords(it.artist).joinToString(" ").startsWith(typed) }
        ?: songs.firstOrNull { it is SongsResult }
        ?: names.firstOrNull()
}

internal fun resultId(item: SearchResultType): String =
    when (item) {
        is SongsResult -> item.videoId
        is VideosResult -> item.videoId
        is AlbumsResult -> item.browseId
        is ArtistsResult -> item.browseId
        is PlaylistsResult -> item.browseId
        else -> item.hashCode().toString()
    }

data class JoseoSearchState(
    /** What the results answer; empty before the first search. */
    val query: String = "",
    val type: SearchType = SearchType.ALL,
    val parts: Map<SearchType, SearchPart> = emptyMap(),
    /** Newest first. */
    val history: List<String> = emptyList(),
    val artists: List<HomeArtist> = emptyList(),
    val fromLibrary: List<LibraryItem> = emptyList(),
    val suggestedQueries: List<String> = emptyList(),
    val suggestedItems: List<SearchResultType> = emptyList(),
) {
    fun items(type: SearchType): List<SearchResultType> = (parts[type] as? SearchPart.Found)?.items.orEmpty()
}

private const val TYPING_PAUSE_MS = 250L
private const val HISTORY_LIMIT = 50

class JoseoSearchViewModel(
    private val searchRepository: SearchRepository,
    private val songRepository: SongRepository,
    private val albumRepository: AlbumRepository,
    private val artistRepository: ArtistRepository,
    private val playlistRepository: PlaylistRepository,
    private val localPlaylistRepository: LocalPlaylistRepository,
    private val analyticsRepository: AnalyticsRepository,
) : BaseViewModel() {
    private val _state = MutableStateFlow(JoseoSearchState())
    val state: StateFlow<JoseoSearchState> = _state.asStateFlow()

    private var library: List<LibraryItem> = emptyList()
    private var typed = ""
    private val searches = mutableListOf<Job>()
    private var typing: Job? = null
    private var libraryJob: Job? = null

    /** Reads the history, the artists and the library again. Called each time Search is shown. */
    fun refresh() {
        viewModelScope.launch { loadHistory() }
        libraryJob?.cancel()
        libraryJob =
            viewModelScope.launch {
                val artists = withContext(Dispatchers.IO) { loadArtists() }
                _state.update { it.copy(artists = artists) }
                library = withContext(Dispatchers.IO) { loadLibrary() }
                showLibraryMatches()
            }
    }

    fun search(text: String) {
        val query = text.trim()
        if (query.isEmpty()) return
        viewModelScope.launch {
            searchRepository.insertSearchHistory(SearchHistory(query)).firstOrNull()
            loadHistory()
        }
        cancelSearches()
        _state.update { it.copy(query = query, parts = emptyMap()) }
        load(shownParts())
    }

    /** Changes the chip. What it needs is asked for only once per query. */
    fun show(type: SearchType) {
        _state.update { it.copy(type = type) }
        retry()
    }

    /** Asks again for whatever is missing on the page shown. */
    fun retry() {
        val parts = _state.value.parts
        if (_state.value.query.isNotEmpty()) load(shownParts().filter { parts[it] == null || parts[it] == SearchPart.Failed })
    }

    /** Back to the start page. The chip goes back to All too. */
    fun clear() {
        cancelSearches()
        _state.update { it.copy(query = "", type = SearchType.ALL, parts = emptyMap()) }
    }

    /** The field changed: the library answers at once, YouTube once the typing rests. */
    fun type(text: String) {
        if (text == typed) return
        typed = text
        showLibraryMatches()
        typing?.cancel()
        if (text.isBlank()) {
            _state.update { it.copy(suggestedQueries = emptyList(), suggestedItems = emptyList()) }
            return
        }
        typing =
            viewModelScope.launch {
                delay(TYPING_PAUSE_MS)
                searchRepository.getSuggestQuery(text).collect { answer ->
                    val found = (answer as? Resource.Success)?.data ?: return@collect
                    _state.update { it.copy(suggestedQueries = found.queries, suggestedItems = found.recommendedItems) }
                }
            }
    }

    fun forget(query: String) {
        _state.update { state -> state.copy(history = state.history - query) }
        viewModelScope.launch { searchRepository.deleteSearchHistory(query) }
    }

    fun forgetAll() {
        _state.update { it.copy(history = emptyList()) }
        viewModelScope.launch { searchRepository.deleteSearchHistory() }
    }

    /** Plays a song and goes on with its radio, as SimpMusic's search does. */
    fun play(
        track: Track,
        queueName: String,
        clickType: String = Config.SONG_CLICK,
    ) {
        setQueueData(
            QueueData.Data(
                listTracks = arrayListOf(track),
                firstPlayedTrack = track,
                playlistId = "RDAMVM${track.videoId}",
                playlistName = queueName,
                playlistType = PlaylistType.RADIO,
                continuation = null,
            ),
        )
        loadMediaItem(track, clickType)
    }

    private fun shownParts(): List<SearchType> = _state.value.type.let { if (it == SearchType.ALL) OVERVIEW_PARTS else listOf(it) }

    private fun cancelSearches() {
        searches.forEach { it.cancel() }
        searches.clear()
    }

    private fun load(types: List<SearchType>) {
        val query = _state.value.query
        _state.update { state -> state.copy(parts = state.parts + types.map { it to SearchPart.Loading }) }
        types.forEach { type -> searches += viewModelScope.launch { load(query, type) } }
    }

    private suspend fun load(
        query: String,
        type: SearchType,
    ) {
        var answered = false
        ask(query, type).collect { answer ->
            val items = (answer as? Resource.Success)?.data ?: return@collect
            answered = true
            _state.update { if (it.query == query) it.copy(parts = it.parts + (type to SearchPart.Found(items.distinctBy(::resultId)))) else it }
        }
        if (!answered) _state.update { if (it.query == query) it.copy(parts = it.parts + (type to SearchPart.Failed)) else it }
    }

    private fun ask(
        query: String,
        type: SearchType,
    ): Flow<Resource<out List<SearchResultType>>> =
        when (type) {
            SearchType.ALL, SearchType.SONGS -> searchRepository.getSearchDataSong(query)
            SearchType.VIDEOS -> searchRepository.getSearchDataVideo(query)
            SearchType.ALBUMS -> searchRepository.getSearchDataAlbum(query)
            SearchType.ARTISTS -> searchRepository.getSearchDataArtist(query)
            SearchType.PLAYLISTS -> searchRepository.getSearchDataPlaylist(query)
            SearchType.FEATURED_PLAYLISTS -> searchRepository.getSearchDataFeaturedPlaylist(query)
            SearchType.PODCASTS -> searchRepository.getSearchDataPodcast(query)
        }

    private fun showLibraryMatches() = _state.update { it.copy(fromLibrary = libraryMatches(library, typed)) }

    private suspend fun loadHistory() {
        val stored =
            searchRepository
                .getSearchHistory()
                .firstOrNull()
                .orEmpty()
                .map { it.query }
                .asReversed()
        _state.update { it.copy(history = stored.take(HISTORY_LIMIT)) }
    }

    private suspend fun loadArtists(): List<HomeArtist> {
        val listened = analyticsRepository.queryTopArtistsLastXDays(90).firstOrNull().orEmpty().map { it.channelId }
        val followed = artistRepository.getFollowedArtists().firstOrNull().orEmpty().map { it.channelId }
        return (listened + followed)
            .filter { it.startsWith("UC") }
            .distinct()
            .take(15)
            .mapNotNull { id -> artistRepository.getArtistById(id).firstOrNull() }
            .filter { it.name.isNotBlank() }
            .map { HomeArtist(it.channelId, it.name, it.thumbnails) }
    }

    /** Followed artists, playlists, saved albums, and every song liked, downloaded, played or in a playlist. */
    private suspend fun loadLibrary(): List<LibraryItem> {
        val playlists = localPlaylistRepository.getAllLocalPlaylists().firstOrNull().orEmpty()
        val songs = LinkedHashMap<String, SongEntity>()
        songRepository.getLikedSongs().firstOrNull().orEmpty().forEach { songs[it.videoId] = it }
        songRepository.getDownloadedSongs().firstOrNull().orEmpty().forEach { songs.getOrPut(it.videoId) { it } }
        songRepository.getAllSongs(1_000).firstOrNull().orEmpty()
            .filter { it.totalPlayTime > 0 || it.downloadState == DownloadState.STATE_DOWNLOADED }
            .forEach { songs.getOrPut(it.videoId) { it } }
        playlists.flatMap { it.tracks.orEmpty() }.distinct().filter { it !in songs }.chunked(500).forEach { ids ->
            songRepository.getSongsByListVideoId(ids).firstOrNull().orEmpty().forEach { songs.getOrPut(it.videoId) { it } }
        }
        val artists = artistRepository.getFollowedArtists().firstOrNull().orEmpty()
        val albums: List<AlbumEntity> = albumRepository.getLikedAlbums().firstOrNull().orEmpty()
        val saved = playlistRepository.getLikedPlaylists().firstOrNull().orEmpty()
        return artists.map { LibraryItem(LibraryKind.ARTIST, it.channelId, it.name, "", it.thumbnails) } +
            playlists.map { LibraryItem(LibraryKind.PLAYLIST, it.id.toString(), it.title, "", it.thumbnail) } +
            albums.map { LibraryItem(LibraryKind.ALBUM, it.browseId, it.title, it.artistName.orEmpty().connectArtists(), it.thumbnails) } +
            saved.map { LibraryItem(LibraryKind.SAVED_PLAYLIST, it.id, it.title, "", it.thumbnails) } +
            songs.values.map { LibraryItem(LibraryKind.SONG, it.videoId, it.title, it.artistName.orEmpty().connectArtists(), it.thumbnails, it) }
    }
}
