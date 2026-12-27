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
package com.maxrave.simpmusic.sala

import com.maxrave.data.listentogether.ListenTogetherPlaybackBridge
import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.domain.data.model.listentogether.ListenTogetherRoom
import com.maxrave.domain.data.model.listentogether.RoomConnection
import com.maxrave.domain.data.model.listentogether.RoomMember
import com.maxrave.domain.data.model.listentogether.RoomQueueInfo
import com.maxrave.domain.data.model.listentogether.RoomSuggestion
import com.maxrave.domain.data.model.listentogether.RoomTrack
import com.maxrave.domain.data.model.searchResult.songs.Artist
import com.maxrave.domain.data.model.searchResult.songs.Thumbnail
import com.maxrave.domain.data.model.streams.YouTubeWatchEndpoint
import com.maxrave.domain.data.player.PlayerConstants
import com.maxrave.domain.manager.DataStoreManager
import com.maxrave.domain.mediaservice.handler.MediaPlayerHandler
import com.maxrave.domain.mediaservice.handler.PlayerEvent
import com.maxrave.domain.mediaservice.handler.PlaylistType
import com.maxrave.domain.mediaservice.handler.playingId
import com.maxrave.domain.mediaservice.handler.songId
import com.maxrave.domain.mediaservice.handler.syncUpcoming
import com.maxrave.domain.mediaservice.handler.upcomingTracks
import com.maxrave.domain.repository.AnalyticsRepository
import com.maxrave.domain.repository.HomeRepository
import com.maxrave.domain.repository.ListenTogetherRepository
import com.maxrave.domain.repository.SongRepository
import com.maxrave.domain.utils.Resource
import com.maxrave.domain.utils.toTrack
import com.maxrave.logger.Logger
import com.maxrave.simpmusic.utils.awaitConnected
import com.maxrave.simpmusic.viewModel.UIEvent
import com.maxrave.simpmusic.viewModel.loadReplayMixSongs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

// Added for Joseo.

data class SalaSong(
    val id: String,
    val title: String,
    val artist: String,
    val cover: String?,
    /** Who asked for it. Null when the room picked it by itself. */
    val by: String?,
)

data class SalaState(
    val code: String? = null,
    val isHost: Boolean = false,
    val members: List<RoomMember> = emptyList(),
    val playing: SalaSong? = null,
    val upcoming: List<SalaSong> = emptyList(),
    val ajustes: SalaAjustes = SalaAjustes(),
    /** Opening or entering one. */
    val busy: Boolean = false,
) {
    val active get() = code != null
}

enum class SalaNews { ADDED, LIST_ADDED, ALREADY_PLAYING, NO_SERVER, NOT_FOUND, CUT, SKIP_ASKED }

/**
 * A room: friends with one queue and the same song sounding for all of them. The phone that opened it
 * plays the room's queue and keeps it filled; the others ask it for changes. Built on SimpMusic's Listen
 * Together, whose server passes on a guest's messages only as song suggestions, so every request here is
 * one, with ids of our own (`joseo:…`) for what is not a song.
 */
class Sala(
    private val rooms: ListenTogetherRepository,
    private val bridge: ListenTogetherPlaybackBridge,
    private val handler: MediaPlayerHandler,
    private val songRepository: SongRepository,
    private val homeRepository: HomeRepository,
    private val listas: ListasDeEstilo,
    private val analyticsRepository: AnalyticsRepository,
    private val dataStoreManager: DataStoreManager,
    private val say: suspend (SalaNews) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val mezcla = SalaMezcla()

    /** Song id to who asked for it. The host's copy; guests read it off the queue. */
    private val askedBy = MutableStateFlow<Map<String, String>>(emptyMap())
    private val hostAjustes = MutableStateFlow(SalaAjustes())
    private val busy = MutableStateFlow(false)
    private val tastes = mutableMapOf<String, List<Track>>()
    private val heard = mutableSetOf<String>()
    private val answered = mutableSetOf<String>()

    /** Songs that came inside a playlist: one asked for by itself goes before the rest of its owner's. */
    private val fromLists = mutableSetOf<String>()

    /** What guests asked for and is not in the queue yet. A playlist arrives song by song. */
    private val arriving = mutableListOf<Asked>()
    private var placing: Job? = null
    private var radio: List<Track> = emptyList()
    private val editing = Mutex()
    private var started = false
    private var opening: Job? = null

    private val _invitation = MutableStateFlow<String?>(null)

    /** A code that came in a link or a QR. It fills the field in; entering stays the user's tap. */
    val invitation: StateFlow<String?> = _invitation.asStateFlow()

    val state: StateFlow<SalaState> =
        combine(
            rooms.room,
            combine(handler.queueData, handler.nowPlaying, ::Pair),
            askedBy,
            hostAjustes,
            busy,
        ) { room, _, asked, ajustes, isBusy -> room.toState(asked, ajustes, isBusy) }
            .stateIn(scope, SharingStarted.Eagerly, SalaState())

    val active: Boolean get() = rooms.room.value.inRoom
    private val isHost: Boolean get() = rooms.room.value.let { it.inRoom && it.isHost }

    /**
     * What the player's buttons do in a room, where the song is everyone's. True when it is dealt with
     * here: skipping skips for all of them, a guest cannot move the song, and the order is the room's.
     */
    fun handles(event: UIEvent): Boolean {
        if (!active) return false
        when (event) {
            UIEvent.Next -> skip()
            UIEvent.Shuffle, UIEvent.Repeat -> Unit
            UIEvent.Previous, UIEvent.SkipToPrevious, UIEvent.Backward, UIEvent.Forward, is UIEvent.UpdateProgress -> return !isHost
            else -> return false
        }
        return true
    }

    fun invite(code: String?) {
        _invitation.value = code
    }

    suspend fun savedName(): String =
        dataStoreManager.getString(NAME_KEY).first().orEmpty().ifBlank {
            dataStoreManager.getString("AccountName").first().orEmpty().substringBefore(' ')
        }

    fun open(name: String) = enter(name, SalaNews.NO_SERVER) { rooms.createRoom(it) }

    fun join(
        code: String,
        name: String,
    ) = enter(name, SalaNews.NOT_FOUND) { rooms.joinRoom(code, it) }

    private fun enter(
        name: String,
        whenRefused: SalaNews,
        ask: (String) -> Unit,
    ) {
        if (opening?.isActive == true) return
        val shown = name.trim().take(MAX_NAME)
        start()
        opening =
            scope.launch {
                busy.value = true
                try {
                    dataStoreManager.putString(NAME_KEY, shown)
                    forget()
                    // The code is the key to the room: whoever has it comes in without the host tapping.
                    rooms.autoApproveJoins = true
                    if (!rooms.room.value.isConnected) {
                        rooms.connect()
                        val connected = withTimeoutOrNull(CONNECT_FOR) { rooms.room.map { it.connection }.awaitConnected() }
                        if (connected != true) {
                            rooms.disconnect()
                            say(SalaNews.NO_SERVER)
                            return@launch
                        }
                    }
                    rooms.clearError()
                    ask(shown)
                    val answer = withTimeoutOrNull(ENTER_FOR) { rooms.room.first { it.inRoom || it.error != null } }
                    if (answer?.inRoom != true) {
                        rooms.cancelJoin()
                        rooms.clearError()
                        rooms.disconnect()
                        say(if (answer == null) SalaNews.NO_SERVER else whenRefused)
                    } else {
                        _invitation.value = null
                    }
                } finally {
                    busy.value = false
                }
            }
    }

    fun leave() {
        scope.launch {
            rooms.leaveRoom()
            forget()
            // The goodbye goes out on its own; closing at once would take it along.
            delay(500)
            if (!active) rooms.disconnect()
        }
    }

    fun add(tracks: List<Track>) {
        scope.launch {
            val playing = if (isHost) handler.playingId() else rooms.room.value.currentTrack?.id
            if (tracks.isEmpty()) return@launch
            if (tracks.size == 1 && tracks.first().videoId == playing) {
                say(SalaNews.ALREADY_PLAYING)
                return@launch
            }
            val songs = tracks.distinctBy { it.videoId }
            val isList = songs.size > 1
            // Said first: a guest's playlist takes a while to go out.
            say(if (isList) SalaNews.LIST_ADDED else SalaNews.ADDED)
            if (isHost) {
                val mine = me()
                place(songs.take(MAX_AT_ONCE).map { Asked(it, mine, isList) })
            } else {
                songs.take(MAX_FROM_A_GUEST).forEach {
                    val track = it.toRoomTrack()
                    rooms.suggestTrack(if (isList) track.copy(suggestedBy = LIST) else track)
                    if (isList) delay(PACE)
                }
            }
        }
    }

    /** Takes back everything I asked for that has not sounded yet. */
    fun removeMine() {
        scope.launch { if (isHost) takeAllOf(me()) else rooms.suggestTrack(RoomTrack(id = REMOVE, title = ALL_MINE, artist = MARK_ARTIST)) }
    }

    fun remove(songId: String) {
        scope.launch { if (isHost) take(songId) else rooms.suggestTrack(RoomTrack(id = REMOVE, title = songId, artist = MARK_ARTIST)) }
    }

    fun setAjustes(ajustes: SalaAjustes) {
        if (isHost) {
            hostAjustes.value = ajustes
        } else {
            rooms.suggestTrack(RoomTrack(id = AJUSTES, title = ajustes.encode(), artist = MARK_ARTIST))
        }
    }

    /** Skips the song for everyone. The song goes along, so two people tapping at once skip only one. */
    fun skip() {
        val current = (if (isHost) handler.playingId() else rooms.room.value.currentTrack?.id) ?: return
        scope.launch {
            if (isHost) {
                skipIfPlaying(current)
            } else {
                rooms.suggestTrack(RoomTrack(id = SKIP, title = current, artist = MARK_ARTIST))
                say(SalaNews.SKIP_ASKED)
            }
        }
    }

    // ── What keeps going while in a room ──

    /** Once, the first time a room is opened: nobody who never uses one pays for it. */
    private fun start() {
        if (started) return
        started = true
        bridge.start()
        scope.launch { rooms.room.collect { room -> if (room.isHost) room.suggestions.forEach { answer(it) } } }
        scope.launch { rooms.room.map { it.inRoom to it.isHost }.distinctUntilChanged().collectLatest { (inRoom, host) -> whileInRoom(inRoom, host) } }
        scope.launch { sendMyTaste() }
        scope.launch {
            var wasIn = false
            rooms.room.collect { room ->
                if (wasIn && !room.inRoom && room.connection is RoomConnection.Failed) say(SalaNews.CUT)
                wasIn = room.inRoom
            }
        }
        scope.launch {
            combine(askedBy, hostAjustes, ::Pair).collect { (asked, ajustes) -> rooms.queueInfo = RoomQueueInfo(ajustes.encode(), asked) }
        }
    }

    private suspend fun whileInRoom(
        inRoom: Boolean,
        host: Boolean,
    ) {
        if (!inRoom) return
        // Everyone has to be on the same list, in the same order.
        handler.player.shuffleModeEnabled = false
        handler.player.repeatMode = PlayerConstants.REPEAT_MODE_OFF
        if (!host) return
        // The room may come from another phone that left: what it had agreed on goes on.
        val room = rooms.room.value
        SalaAjustes.decode(room.queueTitle)?.let { hostAjustes.value = it }
        askedBy.value = room.queue.filter { it.suggestedBy.isNotBlank() }.associate { it.id to it.suggestedBy }
        val inherited = room.queue.isNotEmpty()
        tastes[me()] = myTaste()
        handler.playingId()?.let(heard::add)
        if (!inherited) {
            refill(keepAuto = false)
            // Whoever opens a room wants to hear it, and nobody else in it can press play.
            if (!handler.player.playWhenReady) handler.player.play()
        }
        // From here on the queue is looked after for as long as this phone is the host.
        val retry = MutableStateFlow(0)
        combine(handler.nowPlaying.map { it?.songId() }, handler.queueData, hostAjustes, retry) { playing, _, ajustes, _ -> playing to ajustes }
            .let { changes ->
                var last = hostAjustes.value
                // Conflated and never cancelled: filling the queue changes it, which comes back in here.
                changes.conflate().collect { (playing, ajustes) ->
                    playing?.let(heard::add)
                    val changed = ajustes != last
                    if (changed) radio = emptyList()
                    if (!changed && handler.upcomingTracks().size >= KEEP_AHEAD) return@collect
                    if (refill(keepAuto = !changed)) {
                        last = ajustes
                    } else {
                        // No connection, most likely. The songs left keep playing meanwhile.
                        delay(RETRY_AFTER)
                        retry.value++
                    }
                }
            }
    }

    private suspend fun answer(suggestion: RoomSuggestion) {
        if (!answered.add(suggestion.suggestionId)) return
        // Answered at once so the server frees its place: it holds ten per person.
        rooms.rejectSuggestion(suggestion.suggestionId)
        val track = suggestion.track
        when {
            track.id == AJUSTES -> SalaAjustes.decode(track.title)?.let { hostAjustes.value = it }
            track.id == SKIP -> skipIfPlaying(track.title)
            track.id == REMOVE && track.title == ALL_MINE -> takeAllOf(suggestion.fromUsername)
            track.id == REMOVE -> take(track.title)
            track.id.startsWith(OURS) -> Unit
            track.suggestedBy == TASTE -> tastes[suggestion.fromUsername] = (tastes[suggestion.fromUsername].orEmpty() + track.toTrack()).takeLast(MAX_TASTE)
            else -> arrive(Asked(track.toTrack(), suggestion.fromUsername, fromList = track.suggestedBy == LIST))
        }
    }

    /** Places what guests ask for in handfuls: every change of the queue goes out to everyone's phone. */
    private fun arrive(asked: Asked) {
        arriving += asked
        if (placing?.isActive == true) return
        placing =
            scope.launch {
                delay(FIRST_HANDFUL_AFTER)
                while (arriving.isNotEmpty()) {
                    val handful = arriving.toList()
                    arriving.clear()
                    place(handful)
                    delay(NEXT_HANDFUL_AFTER)
                }
            }
    }

    private suspend fun skipIfPlaying(songId: String) {
        if (handler.playingId() == songId) handler.onPlayerEvent(PlayerEvent.Next)
    }

    private class Asked(
        val track: Track,
        val by: String,
        val fromList: Boolean,
    )

    /** Puts [songs] with the ones asked for before, taking turns, ahead of what the room picked by itself. */
    private suspend fun place(songs: List<Asked>) =
        editing.withLock {
            val playing = handler.playingId()
            val (asked, auto) = handler.upcomingTracks().partition { it.videoId in askedBy.value }
            val there = asked.map { it.videoId }.toSet()
            // One that two people want stays where the first one put it.
            val new = songs.filter { it.track.videoId != playing && it.track.videoId !in there }.distinctBy { it.track.videoId }
            val ids = new.map { it.track.videoId }.toSet()
            new.forEach { if (it.fromList) fromLists += it.track.videoId else fromLists -= it.track.videoId }
            // Asked for by itself, though it was already waiting inside a playlist: sooner, then.
            songs.filter { !it.fromList && it.track.videoId in there }.forEach { fromLists -= it.track.videoId }
            askedBy.value += new.associate { it.track.videoId to it.by }
            val who = askedBy.value
            val turns =
                takingTurns(
                    songs = asked + new.map { it.track },
                    last = playing?.let(who::get),
                    by = { who[it.videoId].orEmpty() },
                    fromList = { it.videoId in fromLists },
                )
            show(turns + auto.filter { it.videoId !in ids })
        }

    private suspend fun takeAllOf(name: String) {
        arriving.removeAll { it.by == name }
        editing.withLock {
            val playing = handler.playingId()
            val theirs = askedBy.value.filter { (id, by) -> by == name && id != playing }.keys
            if (theirs.isEmpty()) return@withLock
            askedBy.value -= theirs
            show(handler.upcomingTracks().filter { it.videoId !in theirs })
        }
    }

    private suspend fun take(songId: String) =
        editing.withLock {
            heard += songId
            askedBy.value -= songId
            show(handler.upcomingTracks().filter { it.videoId != songId })
        }

    /** Adds what the room picks by itself. False when there was nothing to add. */
    private suspend fun refill(keepAuto: Boolean): Boolean {
        val ajustes = hostAjustes.value
        val discoveries = discoveries(ajustes)
        return editing.withLock {
            val waiting = handler.upcomingTracks().filter { keepAuto || it.videoId in askedBy.value }
            val songs =
                mezcla.pick(
                    count = FILL_TO - waiting.size,
                    // A mood or a style picked by the room comes before anyone's taste.
                    tastes = if (ajustes.isEmpty) tastes else emptyMap(),
                    discoveries = discoveries,
                    heard = heard + waiting.map { it.videoId },
                    lastArtist = waiting.lastOrNull()?.mainArtist(),
                )
            if (songs.isEmpty() && waiting.isEmpty()) return@withLock false
            show(waiting + songs)
            songs.isNotEmpty() || waiting.size >= KEEP_AHEAD
        }
    }

    private suspend fun show(upcoming: List<Track>) {
        val nothingLoaded = handler.player.mediaItemCount == 0
        handler.syncUpcoming(upcoming) {
            // Not a playlist nor a radio of its own any more, so nothing else keeps adding to it.
            it.copy(playlistId = null, playlistName = null, playlistType = PlaylistType.PLAYLIST, continuation = null)
        }
        if (nothingLoaded && upcoming.isNotEmpty()) handler.player.play()
    }

    /**
     * Songs nobody asked for nor brought: out of YouTube Music's own playlists when there are styles, and
     * otherwise the radio of the mood, or of somebody's song. A mood in YouTube's radio drowns the style
     * it is combined with (house and happy brought Mambo No. 5), hence the playlists.
     */
    private suspend fun discoveries(ajustes: SalaAjustes): List<Track> {
        radio = radio.filter { it.videoId !in heard }
        if (radio.size >= FILL_TO) return radio
        val found =
            withContext(Dispatchers.IO) {
                if (ajustes.styles.isEmpty()) {
                    val seeds = tastes.values.mapNotNull { it.randomOrNull()?.videoId }.shuffled().take(MAX_SEEDS)
                    val songs = seeds.ifEmpty { listOf(handler.playingId() ?: SalaStyle.POP.song) }
                    homeRepository.radioId(songs.map { "RDATv$it" }, listOfNotNull(ajustes.mood?.chip))?.let { listas.songsOf(it) }.orEmpty()
                } else {
                    ajustes.styles.shuffled().take(MAX_SEEDS).flatMap { style ->
                        listas.songs(style, ajustes.mood)
                    }
                }
            }
        val known = radio.map { it.videoId }.toSet()
        radio = radio + found.filter { it.videoId !in known }.shuffled()
        return radio
    }

    // ── Everyone's taste ──

    private suspend fun myTaste(): List<Track> =
        withContext(Dispatchers.IO) {
            val most = loadReplayMixSongs(analyticsRepository, songRepository).take(60).shuffled().take(MAX_TASTE * 2 / 3)
            val liked = songRepository.getLikedSongs().firstOrNull().orEmpty().shuffled()
            (most + liked).distinctBy { it.videoId }.take(MAX_TASTE).map { it.toTrack() }
        }

    /** A guest tells the host what it listens to, once per room and again if another phone takes over. */
    private suspend fun sendMyTaste() {
        rooms.room
            .map { room ->
                val hostId = room.members.firstOrNull { it.isHost }?.userId
                if (room.inRoom && !room.isHost && SalaAjustes.decode(room.queueTitle) != null) room.roomCode to hostId else null
            }.distinctUntilChanged()
            .collectLatest { target ->
                if (target == null) return@collectLatest
                myTaste().forEach {
                    rooms.suggestTrack(it.toRoomTrack().copy(suggestedBy = TASTE))
                    delay(PACE)
                }
            }
    }

    fun myName(): String = me()

    private fun me(): String =
        rooms.room.value.let { room -> room.members.firstOrNull { it.userId == room.selfUserId }?.username }.orEmpty().ifBlank { "Joseo" }

    private fun forget() {
        askedBy.value = emptyMap()
        hostAjustes.value = SalaAjustes()
        tastes.clear()
        heard.clear()
        answered.clear()
        fromLists.clear()
        placing?.cancel()
        arriving.clear()
        radio = emptyList()
        listas.forgetUsed()
    }

    private fun ListenTogetherRoom.toState(
        asked: Map<String, String>,
        ajustes: SalaAjustes,
        isBusy: Boolean,
    ): SalaState {
        if (!inRoom) return SalaState(busy = isBusy)
        val now =
            if (isHost) {
                handler.nowPlaying.value?.takeIf { it.mediaId.isNotBlank() }?.let {
                    SalaSong(it.songId(), it.metadata.title.orEmpty(), it.metadata.artist.orEmpty(), it.metadata.artworkUri, asked[it.songId()])
                }
            } else {
                currentTrack?.toSong()
            }
        return SalaState(
            code = roomCode,
            isHost = isHost,
            members = members,
            playing = now,
            upcoming =
                if (isHost) {
                    handler.upcomingTracks().map {
                        SalaSong(it.videoId, it.title, it.artists.orEmpty().joinToString(", ") { a -> a.name }, it.thumbnails?.lastOrNull()?.url, asked[it.videoId])
                    }
                } else {
                    queue.map { it.toSong() }
                },
            ajustes = if (isHost) ajustes else SalaAjustes.decode(queueTitle) ?: SalaAjustes(),
            busy = isBusy,
        )
    }

    private companion object {
        const val TAG = "Sala"
        const val NAME_KEY = "sala_nombre"
        const val MAX_NAME = 24

        /** Song ids of our own messages. A YouTube id has no colon. */
        const val OURS = "joseo:"
        const val AJUSTES = "joseo:ajustes"
        const val SKIP = "joseo:saltar"
        const val REMOVE = "joseo:quitar"
        const val TASTE = "joseo:gusto"
        const val LIST = "joseo:lista"
        const val MARK_ARTIST = "Joseo"

        /** Instead of a song id, when taking back all of one's own. */
        const val ALL_MINE = "*"

        const val KEEP_AHEAD = 5
        const val FILL_TO = 12
        const val MAX_AT_ONCE = 200

        /** A guest's songs travel one by one, so a very long playlist would take minutes to go out. */
        const val MAX_FROM_A_GUEST = 100
        const val MAX_TASTE = 24
        const val MAX_SEEDS = 3
        val PACE = 250.milliseconds
        val FIRST_HANDFUL_AFTER = 600.milliseconds
        val NEXT_HANDFUL_AFTER = 2500.milliseconds
        val CONNECT_FOR = 20.seconds
        val ENTER_FOR = 15.seconds
        val RETRY_AFTER = 6.seconds
    }
}

private fun RoomTrack.toSong() = SalaSong(id, title, artist, thumbnail.ifBlank { null }, suggestedBy.ifBlank { null })

private fun Track.toRoomTrack() =
    RoomTrack(
        id = videoId,
        title = title.take(120).ifBlank { videoId },
        artist = artists.orEmpty().joinToString(", ") { it.name }.take(120),
        durationMs = (durationSeconds ?: 0) * 1000L,
        thumbnail = thumbnails?.lastOrNull()?.url.orEmpty(),
    )

private fun RoomTrack.toTrack() =
    Track(
        album = null,
        artists = artist.split(", ").filter { it.isNotBlank() }.map { Artist(null, it) },
        duration = null,
        durationSeconds = (durationMs / 1000).toInt().takeIf { it > 0 },
        isAvailable = true,
        isExplicit = false,
        likeStatus = null,
        // Square, so the player reads it as a song and not as a video.
        thumbnails = thumbnail.ifBlank { null }?.let { listOf(Thumbnail(544, it, 544)) },
        title = title,
        videoId = id,
        videoType = null,
        category = null,
        feedbackTokens = null,
        resultType = null,
    )
