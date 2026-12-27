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
import com.maxrave.common.LOCAL_PLAYLIST_ID
import com.maxrave.domain.data.entities.AlbumEntity
import com.maxrave.domain.data.entities.LocalPlaylistEntity
import com.maxrave.domain.data.entities.SongEntity
import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.domain.data.model.browse.artist.ArtistBrowse
import com.maxrave.domain.extension.now
import com.maxrave.domain.manager.DataStoreManager
import com.maxrave.domain.mediaservice.handler.PlaylistType
import com.maxrave.domain.mediaservice.handler.QueueData
import com.maxrave.domain.repository.AlbumRepository
import com.maxrave.domain.repository.AnalyticsRepository
import com.maxrave.domain.repository.ArtistRepository
import com.maxrave.domain.repository.CommonRepository
import com.maxrave.domain.repository.LocalPlaylistRepository
import com.maxrave.domain.repository.PlaylistRepository
import com.maxrave.domain.repository.SongRepository
import com.maxrave.domain.utils.Resource
import com.maxrave.domain.utils.connectArtists
import com.maxrave.domain.utils.toTrack
import com.maxrave.simpmusic.home.DailyMix
import com.maxrave.simpmusic.home.FlowMood
import com.maxrave.simpmusic.home.Stations
import com.maxrave.simpmusic.home.dailyMixes
import com.maxrave.simpmusic.home.inspiringSongs
import com.maxrave.simpmusic.home.isStandIn
import com.maxrave.simpmusic.sala.SalaStyle
import com.maxrave.simpmusic.viewModel.base.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.number
import org.jetbrains.compose.resources.getString
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.home_mix_of
import simpmusic.composeapp.generated.resources.home_station_failed
import kotlin.random.Random

// Added for Musiquita: a Home made of what the listener plays, likes and follows, not of YouTube's feed.

/** The shelves of Home. [id] is what settings store, so it never changes. */
enum class HomeSection(
    val id: String,
) {
    FLOW("flow"),
    INSPIRED("inspired"),
    DAILY("daily"),
    RECENT("recent"),
    PLAYLISTS("playlists"),
    MOST_PLAYED("most_played"),
    FORGOTTEN("forgotten"),
    ALBUMS("albums"),
    ARTISTS("artists"),
    NEW_RELEASES("new_releases"),
}

data class HomeSectionSetting(
    val section: HomeSection,
    val visible: Boolean = true,
)

const val MUSIQUITA_HOME_SECTIONS_KEY = "musiquita_home_sections"

/** Reads `recent:1,albums:0`; a section the stored text does not know goes where Home has it, shown. */
internal fun parseHomeSections(stored: String?): List<HomeSectionSetting> {
    val known =
        stored
            .orEmpty()
            .split(',')
            .mapNotNull { entry ->
                val section = HomeSection.entries.firstOrNull { it.id == entry.substringBefore(':') } ?: return@mapNotNull null
                HomeSectionSetting(section, entry.substringAfter(':', "1") != "0")
            }.distinctBy { it.section }
    return HomeSection.entries
        .filter { section -> known.none { it.section == section } }
        .fold(known) { list, section ->
            val at = section.ordinal.coerceAtMost(list.size)
            list.take(at) + HomeSectionSetting(section) + list.drop(at)
        }
}

internal fun List<HomeSectionSetting>.toStored(): String = joinToString(",") { "${it.section.id}:${if (it.visible) 1 else 0}" }

data class HomeAlbum(
    val browseId: String,
    val title: String,
    val artist: String,
    val year: String,
    val cover: String?,
)

data class HomeArtist(
    val channelId: String,
    val name: String,
    val picture: String?,
)

enum class HomePlaceKind { ALBUM, PLAYLIST, ARTIST }

/** An album, playlist or artist opened not long ago, to go back to. */
data class HomePlace(
    val kind: HomePlaceKind,
    val id: String,
    val title: String,
    val subtitle: String?,
    val picture: String?,
)

/** One of today's mixes with the faces and names its card shows. */
data class HomeDaily(
    val mix: DailyMix,
    val pictures: List<String>,
    val artists: List<String>,
)

data class MusiquitaHomeState(
    /** False until the local data has been read once, so Home never flashes as empty. */
    val loaded: Boolean = false,
    val likedCount: Int = 0,
    val downloadedCount: Int = 0,
    val inspiring: List<SongEntity> = emptyList(),
    val daily: List<HomeDaily> = emptyList(),
    val recent: List<HomePlace> = emptyList(),
    val mostPlayed: List<SongEntity> = emptyList(),
    val forgotten: List<SongEntity> = emptyList(),
    val newReleases: List<HomeAlbum> = emptyList(),
    val albums: List<HomeAlbum> = emptyList(),
    val playlists: List<LocalPlaylistEntity> = emptyList(),
    val artists: List<HomeArtist> = emptyList(),
) {
    val isEmpty: Boolean
        get() = inspiring.isEmpty() && mostPlayed.isEmpty() && likedCount == 0 && downloadedCount == 0 && playlists.isEmpty() && artists.isEmpty()
}

/**
 * The liked songs not heard for [FORGOTTEN_AFTER_DAYS] days. [SongEntity.inLibrary] is moved to the
 * moment of each play, so it reads as "last played". The pick changes once a day, not on every visit.
 */
internal fun forgottenFavorites(
    liked: List<SongEntity>,
    recentIds: Set<String>,
    today: LocalDate,
): List<SongEntity> {
    val limit = today.minus(FORGOTTEN_AFTER_DAYS, DateTimeUnit.DAY)
    return liked
        .filter { song -> song.videoId !in recentIds && song.inLibrary.date < limit && (song.favoriteAt?.date?.let { it < limit } ?: true) }
        .sortedBy { it.videoId }
        .shuffled(Random(today.toEpochDays().toLong()))
        .take(FORGOTTEN_LIMIT)
}

/** One from each list in turn, so an artist with many albums does not fill the whole shelf. */
internal fun <T> interleave(lists: List<List<T>>): List<T> =
    (0 until (lists.maxOfOrNull { it.size } ?: 0)).flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }

private const val FORGOTTEN_AFTER_DAYS = 21
private const val FORGOTTEN_LIMIT = 20
private const val SHELF_LIMIT = 20
private const val PLACES = 16
private const val PAGE_TTL_HOURS = 6

class MusiquitaHomeViewModel(
    private val dataStoreManager: DataStoreManager,
    private val songRepository: SongRepository,
    private val analyticsRepository: AnalyticsRepository,
    private val artistRepository: ArtistRepository,
    private val localPlaylistRepository: LocalPlaylistRepository,
    private val commonRepository: CommonRepository,
    private val albumRepository: AlbumRepository,
    private val playlistRepository: PlaylistRepository,
    private val stations: Stations,
) : BaseViewModel() {
    private val _state = MutableStateFlow(MusiquitaHomeState())
    val state: StateFlow<MusiquitaHomeState> = _state.asStateFlow()

    val sections: StateFlow<List<HomeSectionSetting>> =
        dataStoreManager
            .getString(MUSIQUITA_HOME_SECTIONS_KEY)
            .map { parseHomeSections(it) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, parseHomeSections(null))

    private class ArtistPage(
        val page: ArtistBrowse,
        val hour: Long,
    )

    private val artistPages = HashMap<String, ArtistPage>()
    private var refreshJob: Job? = null
    private var startJob: Job? = null

    /** The listener's songs, the most heard first and then the liked ones: what the stations play from. */
    private var taste: List<SongEntity> = emptyList()

    private val _starting = MutableStateFlow<String?>(null)

    /** The station that was tapped and is still being prepared. */
    val starting: StateFlow<String?> = _starting.asStateFlow()

    /** The station whose queue is playing. */
    val stationOn: StateFlow<String?> =
        combine(stations.on, mediaPlayerHandler.queueData) { on, queue ->
            on?.id?.takeIf { queue?.data?.playlistId == on.queueId && queue.data.playlistName == on.name }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            commonRepository.getLibraryOverview().collect { overview ->
                _state.update { it.copy(likedCount = overview.favorite.count, downloadedCount = overview.downloaded.count) }
            }
        }
        viewModelScope.launch {
            localPlaylistRepository.getAllLocalPlaylists().collect { playlists ->
                _state.update { state -> state.copy(playlists = playlists.sortedByDescending { it.inLibrary }) }
            }
        }
    }

    fun setSections(sections: List<HomeSectionSetting>) {
        viewModelScope.launch { dataStoreManager.putString(MUSIQUITA_HOME_SECTIONS_KEY, sections.toStored()) }
    }

    /**
     * Reads the local shelves again, then the ones that need the artists' pages. [keepMixes] leaves the
     * songs that offer their mix where they are, for when a new one starts while they are being looked at.
     */
    fun refresh(keepMixes: Boolean = false) {
        refreshJob?.cancel()
        refreshJob =
            viewModelScope.launch {
                withContext(Dispatchers.IO) { loadLocal(keepMixes) }
                withContext(Dispatchers.IO) { loadArtistShelves() }
            }
    }

    private suspend fun loadLocal(keepMixes: Boolean) {
        val today = now().date
        val events = analyticsRepository.getPlaybackEventsByOffset(0, 80).firstOrNull().orEmpty().map { it.videoId }.distinct()
        // Songs played before the history existed: their row still says when they last played.
        val older = songRepository.getAllSongs(300).firstOrNull().orEmpty().filter { it.totalPlayTime > 0 }.map { it.videoId }
        val recent = songs((events + older).distinct().take(40))

        val lately = analyticsRepository.queryTopPlayedSongsLastXDays(30).firstOrNull().orEmpty().filter { it.playCount > 1 }.map { it.videoId }
        val allTime = songRepository.getMostPlayedSongs().firstOrNull().orEmpty().map { it.videoId }
        val mostPlayed = songs((if (lately.size >= 6) lately else (lately + allTime).distinct()).take(30))

        val liked = songRepository.getLikedSongs().firstOrNull().orEmpty()
        val forgotten = forgottenFavorites(liked.filterNot { it.isStandIn() }, events.toSet(), today)
        // Liked long ago or this morning alike, in an order of its own every day.
        val heard = (mostPlayed + recent).distinctBy { it.videoId }
        taste = (heard + liked.shuffled(Random(today.toEpochDays().toLong()))).distinctBy { it.videoId }
        val mixes = dailyMixes(heard + liked, today)
        _state.update {
            it.copy(
                loaded = true,
                inspiring = it.inspiring.takeIf { shown -> keepMixes && shown.isNotEmpty() } ?: inspiringSongs(recent, mostPlayed, liked, today),
                daily = mixes.map { mix -> dailyCard(mix) },
                recent = places(),
                mostPlayed = mostPlayed,
                forgotten = forgotten,
            )
        }
    }

    /** What was opened last: every page moves its row's [AlbumEntity.inLibrary] to now. */
    private suspend fun places(): List<HomePlace> {
        val albums =
            albumRepository.getAllAlbums(PLACES).firstOrNull().orEmpty().map {
                it.inLibrary to HomePlace(HomePlaceKind.ALBUM, it.browseId, it.title, it.artistName?.connectArtists(), it.thumbnails)
            }
        val playlists =
            playlistRepository.getAllPlaylists(PLACES).firstOrNull().orEmpty().map {
                it.inLibrary to HomePlace(HomePlaceKind.PLAYLIST, it.id, it.title, it.author, it.thumbnails)
            }
        val artists =
            artistRepository.getAllArtists(PLACES).firstOrNull().orEmpty().map {
                it.inLibrary to HomePlace(HomePlaceKind.ARTIST, it.channelId, it.name, null, it.thumbnails)
            }
        return (albums + playlists + artists)
            .filter { (_, place) -> place.title.isNotBlank() }
            .sortedByDescending { it.first }
            .map { it.second }
            .take(PLACES)
    }

    /** The faces come from the artists' pages once they are read; until then, from the songs' covers. */
    private suspend fun dailyCard(mix: DailyMix): HomeDaily {
        val page = mix.channelId?.let { artistPages[it]?.page }
        val stored = mix.channelId?.let { artistRepository.getArtistById(it).firstOrNull()?.thumbnails }
        val related = page?.related?.results.orEmpty()
        val faces = listOfNotNull(page?.thumbnails?.lastOrNull()?.url ?: stored) + related.mapNotNull { it.thumbnails.lastOrNull()?.url }
        val covers = mix.songs.mapNotNull { it.thumbnails }.distinct()
        return HomeDaily(
            mix = mix,
            pictures = (if (mix.channelId == null) covers else faces + covers).take(3),
            artists = mix.artists.ifEmpty { related.map { it.title } }.take(3),
        )
    }

    private suspend fun loadArtistShelves() {
        val followed = artistRepository.getFollowedArtists().firstOrNull().orEmpty().map { it.channelId }
        val listened = analyticsRepository.queryTopArtistsLastXDays(90).firstOrNull().orEmpty().map { it.channelId }
        // Without a history yet, the artists of the most played and liked songs.
        val guessed =
            (_state.value.mostPlayed + taste)
                .take(400)
                .mapNotNull { it.artistId?.firstOrNull() }
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .map { it.key }
        val top = (listened + guessed).filter { it.startsWith("UC") }.distinct().take(10)
        val ofMixes = _state.value.daily.mapNotNull { it.mix.channelId }
        // Shown at once from what is stored; the pages fill in the rest.
        _state.update { it.copy(artists = artists(top)) }

        val wanted = (ofMixes + top + followed.take(20)).distinct()
        val slots = Semaphore(3)
        coroutineScope { wanted.map { id -> async { slots.withPermit { loadPage(id) } } }.awaitAll() }

        val today = now().date
        // Early in the year last year's releases are still the new ones.
        val newSince = if (today.month.number <= 2) today.year - 1 else today.year
        val newReleases =
            interleave(followed.mapNotNull { artistPages[it]?.page }.map { page -> page.releases().filter { (it.year.toIntOrNull() ?: 0) >= newSince }.take(4) })
                .distinctBy { it.browseId }
                .take(SHELF_LIMIT)
        val heard = analyticsRepository.queryTopAlbumsLastXDays(365).firstOrNull().orEmpty().map { it.albumBrowseId }.toSet()
        val shown = newReleases.map { it.browseId }.toSet()
        val albums =
            interleave(
                top.mapNotNull { artistPages[it]?.page }.map { page ->
                    page
                        .albumList()
                        .filter { it.browseId !in heard && it.browseId !in shown }
                        .shuffled(Random(today.toEpochDays().toLong()))
                },
            ).distinctBy { it.browseId }.take(SHELF_LIMIT)
        val daily = _state.value.daily.map { dailyCard(it.mix) }
        _state.update { it.copy(newReleases = newReleases, albums = albums, artists = artists(top), daily = daily) }
    }

    private suspend fun songs(videoIds: List<String>): List<SongEntity> {
        if (videoIds.isEmpty()) return emptyList()
        val rows = songRepository.getSongsByListVideoId(videoIds).firstOrNull().orEmpty().associateBy { it.videoId }
        return videoIds.mapNotNull { rows[it] }
    }

    private suspend fun artists(channelIds: List<String>): List<HomeArtist> =
        channelIds.mapNotNull { id ->
            val page = artistPages[id]?.page
            val stored = artistRepository.getArtistById(id).firstOrNull()
            HomeArtist(
                channelId = id,
                name = page?.name?.takeIf { it.isNotBlank() } ?: stored?.name ?: return@mapNotNull null,
                picture = page?.thumbnails?.lastOrNull()?.url ?: stored?.thumbnails,
            )
        }

    private suspend fun loadPage(channelId: String) {
        val hour = hourNow()
        artistPages[channelId]?.let { if (hour - it.hour < PAGE_TTL_HOURS) return }
        val page = withTimeoutOrNull(20_000) { artistRepository.getArtistData(channelId).firstOrNull()?.data } ?: return
        withContext(Dispatchers.Main) { artistPages[channelId] = ArtistPage(page, hour) }
    }

    private fun hourNow(): Long = now().let { it.date.toEpochDays().toLong() * 24 + it.hour }

    private fun ArtistBrowse.albumList(): List<HomeAlbum> =
        albums?.results.orEmpty().map { HomeAlbum(it.browseId, it.title, name, it.year, it.thumbnails.lastOrNull()?.url) }

    private fun ArtistBrowse.releases(): List<HomeAlbum> =
        interleave(
            listOf(
                albumList(),
                singles?.results.orEmpty().map { HomeAlbum(it.browseId, it.title, name, it.year, it.thumbnails.lastOrNull()?.url) },
            ),
        )

    /** The song at once, and then the mix of songs like it, as in the search. */
    fun playMix(song: SongEntity) {
        val track = song.toTrack()
        viewModelScope.launch {
            setQueueData(
                QueueData.Data(
                    listTracks = arrayListOf(track),
                    firstPlayedTrack = track,
                    playlistId = "RDAMVM${track.videoId}",
                    playlistName = getString(Res.string.home_mix_of, song.title),
                    playlistType = PlaylistType.RADIO,
                    continuation = null,
                ),
            )
            loadMediaItem(track, Config.SONG_CLICK)
        }
    }

    /** A whole shelf, from its own play button. */
    fun play(
        songs: List<SongEntity>,
        name: String,
    ) = playList(songs.map { it.toTrack() }, null, name, PlaylistType.RADIO)

    fun shuffleFavorites(name: String) {
        viewModelScope.launch {
            val liked = withContext(Dispatchers.IO) { songRepository.getLikedSongs().firstOrNull().orEmpty() }
            playList(liked.shuffled().map { it.toTrack() }, null, name, PlaylistType.RADIO)
        }
    }

    fun playLocal(playlist: LocalPlaylistEntity) {
        viewModelScope.launch {
            val songs = localPlaylistRepository.getFullPlaylistTracks(playlist.id)
            playList(songs.map { it.toTrack() }, LOCAL_PLAYLIST_ID + playlist.id, playlist.title, PlaylistType.LOCAL_PLAYLIST)
        }
    }

    fun playAlbum(
        browseId: String,
        title: String,
    ) = start("album:$browseId") {
        val answer = withContext(Dispatchers.IO) { albumRepository.getAlbumData(browseId).firstOrNull { it is Resource.Success || it is Resource.Error } }
        playList(answer?.data?.tracks.orEmpty(), browseId, title, PlaylistType.ALBUM)
    }

    fun playMood(mood: FlowMood) = start(mood.stationId) { stations.mood(mood, getString(mood.label), taste) }

    fun playStyle(style: SalaStyle) = start("style:${style.id}") { stations.style(style, getString(style.label)) }

    fun playDaily(mix: DailyMix) = start("daily:${mix.id}") { stations.daily(mix) }

    /** One at a time: tapping another leaves the one being prepared. */
    private fun start(
        id: String,
        prepare: suspend () -> Boolean,
    ) {
        startJob?.cancel()
        startJob =
            viewModelScope.launch {
                _starting.value = id
                try {
                    if (!prepare()) makeToast(getString(Res.string.home_station_failed))
                } finally {
                    if (_starting.value == id) _starting.value = null
                }
            }
    }

    private fun playList(
        tracks: List<Track>,
        id: String?,
        name: String,
        type: PlaylistType,
    ): Boolean {
        val first = tracks.firstOrNull() ?: return false
        setQueueData(
            QueueData.Data(
                listTracks = ArrayList(tracks),
                firstPlayedTrack = first,
                playlistId = id,
                playlistName = name,
                playlistType = type,
                continuation = null,
            ),
        )
        loadMediaItem(first, if (type == PlaylistType.ALBUM) Config.ALBUM_CLICK else Config.PLAYLIST_CLICK, 0)
        return true
    }
}
