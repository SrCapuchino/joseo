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

package com.maxrave.data.listentogether

import com.maxrave.common.MERGING_DATA_TYPE
import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.domain.data.model.listentogether.RoomTrack
import com.maxrave.domain.data.model.searchResult.songs.Artist
import com.maxrave.domain.data.model.searchResult.songs.Thumbnail
import com.maxrave.domain.data.player.GenericMediaItem
import com.maxrave.domain.data.player.GenericMediaMetadata
import com.maxrave.domain.data.player.GenericPlaybackParameters
import com.maxrave.domain.mediaservice.handler.MediaPlayerHandler
import com.maxrave.domain.mediaservice.handler.PlaylistType
import com.maxrave.domain.mediaservice.handler.QueueData
import com.maxrave.domain.mediaservice.handler.playingId
import com.maxrave.domain.mediaservice.handler.songId
import com.maxrave.domain.mediaservice.handler.syncUpcoming
import com.maxrave.domain.mediaservice.handler.upcomingTracks
import com.maxrave.domain.repository.ListenTogetherRepository
import com.maxrave.logger.Logger
import kotlin.concurrent.Volatile
import kotlin.math.abs
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.simpmusic.listentogether.ListenTogetherSession
import org.simpmusic.listentogether.PlaybackActions
import org.simpmusic.listentogether.TrackInfo

private const val PLAY_SETTLE_TIMEOUT_MS = 2_000L

/** Poll step for the settle wait; playWhenReady has no flow to collect. */
private const val PLAY_SETTLE_POLL_MS = 50L
private const val TAG = "ListenTogetherBridge"

/** What the guest reacts to. A data class so `distinctUntilChanged` compares every field. */
private data class RoomSnapshot(
    val track: RoomTrack?,
    val isPlaying: Boolean,
    val position: Long,
    val queueIds: List<String>,
)

/**
 * Joins a Listen Together room to the local player.
 *
 * Lives in `commonMain` and talks only to [MediaPlayerHandler], which is the one interface both
 * platforms implement — Android's `MediaServiceHandlerImpl` and Desktop's
 * `JvmMediaPlayerHandlerImpl` share nothing else, so anything written against a concrete player
 * would have to be written twice and would drift.
 *
 * Direction of travel is decided entirely by who hosts:
 * - **Host** watches the local player and publishes what it does.
 * - **Guest** watches the room and applies what the host did, and publishes nothing.
 *
 * The [applyingRemote] guard is what stops those two from feeding each other: applying a remote
 * pause makes the local player report "paused", which would otherwise be published straight back
 * to the server as a fresh command.
 */
class ListenTogetherPlaybackBridge(
    /**
     * Read through the repository (domain types), written through the session (protocol types).
     *
     * The split is deliberate: reacting to a room is app logic and belongs on our own model, while
     * publishing a command is protocol detail that must not leak upward — putting
     * `sendPlaybackAction` on the domain interface would drag Metrolist's schema into domain.
     */
    private val repository: ListenTogetherRepository,
    private val session: ListenTogetherSession,
    private val handler: MediaPlayerHandler,
    private val scope: CoroutineScope,
) {
    private var started = false
    private var applyingRemote = false
    private var lastPublishedTrackId: String? = null
    private var lastAppliedTrackId: String? = null
    private var lastAppliedQueueIds: List<String> = emptyList()

    /**
     * Whether the room was playing before the command currently being applied.
     *
     * Needed because change_track always says "not playing" — see [watchRoomForGuests].
     */
    private var lastRoomPlaying = false

    /** Added for Joseo: this guest pressed pause, so songs added to the room must not start it again. */
    private var pausedByGuest = false
    private var lastResumeSyncAt = -RESUME_SYNC_EVERY_MS

    // Added for Joseo: where the room is (for a guest) and where the host said it was (for the host), kept
    // as lines that run on by themselves. RoomPace decides what to do when the player leaves its line.
    private val guestPace = GuestPace()
    private val hostPace = HostPace()

    @Volatile
    private var roomLine: PlayLine? = null

    @Volatile
    private var toldLine: PlayLine? = null

    /** The user's own speed and pitch, given back on leaving: a room has everyone at the same speed. */
    private var ownParameters: GenericPlaybackParameters? = null

    /** Idempotent: callers cannot know whether something else already started it. */
    fun start() {
        if (started) return
        started = true
        Logger.i(TAG, "Playback bridge started")
        scope.launch { suppressCrossfadeWhileInRoom() }
        scope.launch { watchRoomForGuests() }
        scope.launch { resyncGuestOnResume() }
        scope.launch { bringStrayGuestBack() }
        scope.launch { publishCurrentStateOnJoin() }
        scope.launch { publishStateWhenSomeoneArrives() }
        scope.launch { publishQueueAsHost() }
        scope.launch { publishTrackChangesAsHost() }
        scope.launch { publishPlayPauseAsHost() }
        scope.launch { keepRoomLine() }
        scope.launch { keepPace() }
        scope.launch { answerBufferBarrier() }
    }

    /**
     * Crossfade overlaps two tracks for seconds, which drifts a room apart at every transition.
     *
     * The user's own setting is left alone — this is a separate override on the player, the same
     * shape as the sleep-timer fade, so a process death mid-room cannot lose their preference.
     */
    private suspend fun suppressCrossfadeWhileInRoom() {
        repository.room
            .map { it.inRoom }
            .distinctUntilChanged()
            .collect { inRoom ->
                withContext(Dispatchers.Main) {
                    handler.player.crossfadeSuppressed = inRoom
                    if (inRoom) {
                        if (ownParameters == null) ownParameters = handler.player.playbackParameters
                    } else {
                        ownParameters?.let { handler.player.playbackParameters = it }
                        ownParameters = null
                    }
                    guestPace.restart()
                    toldLine = null
                }
                pausedByGuest = false
                lastAppliedTrackId = null
                lastAppliedQueueIds = emptyList()
                if (!inRoom) {
                    lastRoomPlaying = false
                } else if (!repository.room.value.isHost) {
                    // Ask for the live position the moment we are in. The state pushed on join
                    // carries the position as of the host's LAST command, which can be minutes old
                    // — obeying it drops a joiner at the start of a song everyone else is halfway
                    // through. sync_state answers with where the room actually is.
                    repository.requestSync()
                }
                Logger.i(TAG, if (inRoom) "Crossfade suppressed for the room" else "Crossfade restored")
            }
    }

    /**
     * A guest may pause, and stays paused.
     *
     * An earlier version forced the guest straight back to the room's state, which made pause
     * impossible — press it and playback resumed instantly. The room is something you listen along
     * with, not something that holds your transport hostage: pausing is local and silent, and
     * pressing play again asks the server where the room actually is now, so resuming lands in the
     * right place instead of wherever this device stopped. This is what Metrolist's manager does
     * (`requestSync` — "call this when a guest presses play/pause").
     */
    private suspend fun resyncGuestOnResume() {
        handler.controlState
            .map { it.isPlaying }
            .distinctUntilChanged()
            .collect { locallyPlaying ->
                val room = repository.room.value
                if (!room.inRoom || room.isHost || applyingRemote) return@collect
                if (!locallyPlaying) {
                    // Added for Joseo: their own pause, not the room's nor a song still loading.
                    if (room.isPlaying && !handler.player.playWhenReady) pausedByGuest = true
                    Logger.i(TAG, "Guest paused locally — leaving the room running")
                    return@collect
                }
                pausedByGuest = false
                // Modified for Joseo: a seek makes the player load, and coming back from that is not
                // the user pressing play. On a slow connection it would ask, seek and load for ever.
                val now = now()
                if (now - lastResumeSyncAt < RESUME_SYNC_EVERY_MS) return@collect
                lastResumeSyncAt = now
                Logger.i(TAG, "Guest resumed — asking the server where the room is")
                repository.requestSync()
            }
    }

    // ─────────────────────────── guest: follow the host ───────────────────────────

    private suspend fun watchRoomForGuests() {
        repository.room
            // The queue is part of the key: without it a room state that changed ONLY its queue
            // compares equal here and is dropped, so the guest never builds the host's queue at all.
            .map {
                RoomSnapshot(
                    track = it.currentTrack,
                    isPlaying = it.isPlaying,
                    position = it.position,
                    queueIds = it.queue.map { t -> t.id },
                ) to (it.inRoom && !it.isHost)
            }
            .distinctUntilChanged()
            .collect { (snapshot, shouldFollow) ->
                if (!shouldFollow) return@collect
                val (track, isPlaying, position, queueIds) = snapshot
                Logger.i(TAG, "Room says: track=${track?.id} playing=$isPlaying pos=$position queue=${queueIds.size}")
                applyingRemote = true
                try {
                    // Rebuild when the track changes OR when the queue behind it does — the queue
                    // can legitimately arrive while the same track keeps playing.
                    val queueChanged = queueIds != lastAppliedQueueIds
                    val trackChanged =
                        track != null && track.id.isNotBlank() && (track.id != lastAppliedTrackId || queueChanged)
                    // The server forces IsPlaying=false on EVERY change_track — protocol default,
                    // not the host pausing. Obeying it pauses the track just loaded, which is why
                    // the guest sat silent on next, prev AND end-of-song alike. Carry the room's
                    // previous intent across the change; a real pause arrives as its own command,
                    // with the track unchanged, and is applied normally.
                    val playing = if (trackChanged && !isPlaying) lastRoomPlaying else isPlaying
                    lastRoomPlaying = playing
                    val playsHere = playing && !pausedByGuest
                    if (trackChanged && track != null) {
                        val sameTrack = track.id == lastAppliedTrackId
                        lastAppliedTrackId = track.id
                        lastAppliedQueueIds = queueIds
                        // Decided BEFORE loading, not corrected afterwards: loading with a hardcoded
                        // playWhenReady=true and letting applyTransport pause it is a race, and the
                        // guest wins it by starting to play in a room the host has paused.
                        // A NEW track still starts where the room is, not at zero: someone joining
                        // a room mid-song must land next to everyone else. Only the same track
                        // being rebuilt (the queue arrived late) keeps the local playhead.
                        val startAt =
                            when {
                                sameTrack -> handler.player.currentPosition
                                // change_track carries position 0, and 0 means "from the top" —
                                // running it through the clock correction turns it into however
                                // long ago the last command was, which can seek past the end.
                                position <= 0L -> 0L
                                else -> session.positionAt(position, playing)
                            }
                        playTrack(track, keepPosition = startAt, playWhenReady = playsHere)
                    }
                    applyTransport(playsHere)
                } catch (e: Exception) {
                    Logger.e(TAG, "Failed to apply remote state: ${e.message}")
                } finally {
                    applyingRemote = false
                }
            }
    }

    /**
     * Modified for Joseo: only whether it plays. Where it plays is [keepPace]'s, which knows a song added to
     * the room from the host moving the song, and can make up a small gap without cutting the sound.
     */
    private suspend fun applyTransport(isPlaying: Boolean) =
        withContext(Dispatchers.Main) {
        // playWhenReady, not isPlaying: a track that is still buffering reports isPlaying=false
        // while already committed to playing, so comparing against it re-issues play() every tick
        // and, worse, lets a stale pause land on a track that was about to start.
        if (isPlaying && !handler.player.playWhenReady) {
            handler.player.play()
        } else if (!isPlaying && handler.player.playWhenReady) {
            handler.player.pause()
        }
    }

    /** Added for Joseo: where the room is, noted the moment it says so and run on from there. */
    private suspend fun keepRoomLine() {
        var song: String? = null
        var ran = false
        repository.room
            .map { it.takeIf { room -> room.inRoom && !room.isHost } }
            .distinctUntilChanged { old, new ->
                old?.currentTrack?.id == new?.currentTrack?.id && old?.isPlaying == new?.isPlaying && old?.position == new?.position
            }.collect { room ->
                val track = room?.currentTrack?.id
                if (room == null || track == null) {
                    roomLine = null
                    song = null
                    return@collect
                }
                val changed = track != song
                // A change of song always says "not playing"; see watchRoomForGuests.
                val playing = room.isPlaying || (changed && ran)
                ran = playing
                song = track
                val now = now()
                val before = roomLine?.positionAt(now)
                val line = PlayLine(session.positionAt(room.position, playing), now, playing)
                roomLine = line
                if (changed || before == null || abs(line.position - before) > MOVED_MS) withContext(Dispatchers.Main) { guestPace.restart() }
            }
    }

    /** Added for Joseo: keeps the guest next to the room, and the room told of where the host really is. */
    private suspend fun keepPace() =
        withContext(Dispatchers.Main) {
            while (isActive) {
                val room = repository.room.value
                delay(if (room.inRoom) PACE_EVERY_MS else IDLE_EVERY_MS)
                try {
                    when {
                        !room.inRoom -> Unit
                        room.isHost -> hostStep()
                        else -> guestStep()
                    }
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    Logger.e(TAG, "Keeping pace failed: ${e.message}")
                }
            }
        }

    private fun guestStep() {
        val line = roomLine ?: return
        val player = handler.player
        // On another song, or stopped by its user: not walking with the room now.
        if (handler.playingId() != repository.room.value.currentTrack?.id || pausedByGuest || applyingRemote) {
            guestPace.restart()
            setSpeed(1f)
            return
        }
        if (line.playing && !player.playWhenReady) return
        when (val move = guestPace.step(now(), player.currentPosition, line)) {
            // Said again every time: another song or the user's own setting may have changed it.
            GuestMove.Stay -> {
                setSpeed(guestPace.speed)
            }

            is GuestMove.Speed -> {
                Logger.i(TAG, "Guest at speed ${move.value} (room ${line.positionAt(now())}, here ${player.currentPosition})")
                setSpeed(move.value)
            }

            is GuestMove.Jump -> {
                val length = player.duration
                if (length > 0 && move.position > length - END_MARGIN_MS) return
                Logger.i(TAG, "Guest moves from ${player.currentPosition} to ${move.position}")
                setSpeed(1f)
                player.seekTo(move.position)
            }
        }
    }

    private fun hostStep() {
        setSpeed(1f)
        val line = toldLine ?: return
        val player = handler.player
        if (applyingRemote || handler.playingId() != lastPublishedTrackId || player.playWhenReady != line.playing) return
        when (val move = hostPace.step(now(), player.currentPosition, line)) {
            HostMove.Quiet -> {
                Unit
            }

            is HostMove.Moved -> {
                Logger.i(TAG, "Host moved to ${move.position}")
                tell(PlaybackActions.SEEK, move.position, line.playing)
            }

            is HostMove.Drifted -> {
                Logger.i(TAG, "Host is really at ${move.position}, told ${line.positionAt(now())}")
                tell(PlaybackActions.PLAY, move.position, playing = true)
            }
        }
    }

    private fun setSpeed(speed: Float) {
        val player = handler.player
        val current = player.playbackParameters
        if (current.speed != speed) player.playbackParameters = GenericPlaybackParameters(speed, current.pitch)
    }

    /** Every word on the song's position goes through here, so [toldLine] is what the room believes. */
    private fun tell(
        action: String,
        position: Long,
        playing: Boolean,
    ) {
        toldLine = PlayLine(position, now(), playing)
        session.sendPlaybackAction(action = action, trackId = "", position = position, trackInfo = null)
    }

    private fun now(): Long = PROCESS_START.elapsedNow().inWholeMilliseconds

    /**
     * Loads the host's track locally.
     *
     * The room only carries a videoId, so the guest resolves its own metadata and stream — which is
     * exactly why two clients on different platforms, or a SimpMusic and a Metrolist client, can
     * share a room at all: both read the same catalogue rather than shipping audio to each other.
     */
    /**
     * Loads the host's track and queue.
     *
     * Built straight from the room's own [TrackInfo], the way Metrolist's manager does
     * (`TrackInfo.toMediaMetadata().toMediaItem()`) — deliberately NOT by resolving metadata from
     * the catalogue first. Two reasons, both learned the hard way:
     *
     * 1. `Track.toGenericMediaItem()` GUESSES song-vs-video from the artwork aspect ratio and
     *    treats the `maxresdefault.jpg` fallback as video. A guest resolving its own metadata lands
     *    on that branch almost every time, ends up on the merged audio+video path, and gets video
     *    with no sound where the host has plain audio.
     * 2. A network round trip per track can hang; `first { it.data != null }` on a flow that never
     *    carries data blocks the whole collector, and with it every later room command.
     *
     * The stream itself is still resolved locally by the player — the room only ever carries ids.
     */
    private suspend fun playTrack(
        info: RoomTrack,
        keepPosition: Long = 0L,
        playWhenReady: Boolean,
    ) {
        val roomQueue = repository.room.value.queue
        // Metrolist's canonicalPlaybackQueue: the current track leads, upcoming follows, no dupes.
        val ordered =
            (listOf(info) + roomQueue.filter { it.id != info.id })
                .filter { it.id.isNotBlank() }
                .distinctBy { it.id }
        Logger.i(TAG, "Guest loading ${info.id} (${info.title}) + ${ordered.size - 1} upcoming")

        // Dispatchers.Main is mandatory, not tidiness: Media3 throws if the player is touched off
        // the main thread, and the bridge runs on the service scope (Default).
        withContext(Dispatchers.Main) {
            // Modified for Joseo: the player usually has the song already, playing or next in line.
            // Loading everything again would cut the sound every time somebody adds a song.
            val upcoming = ordered.drop(1).map { it.toTrack() }
            if (handler.playingId() == info.id) {
                handler.syncUpcoming(upcoming)
                return@withContext
            }
            val ahead = handler.upcomingTracks()
            val next = ahead.indexOfFirst { it.videoId == info.id }
            // The song here is about to end by itself and the room's comes next: cutting its last second
            // would be heard, and waiting is not.
            val left = handler.player.duration - handler.player.currentPosition
            if (next == 0 && playWhenReady && handler.player.isPlaying && left in 0..LET_IT_END_MS) {
                withTimeoutOrNull(left + LET_IT_END_MS) { handler.nowPlaying.first { it?.songId() == info.id } }
                if (handler.playingId() == info.id) {
                    handler.syncUpcoming(upcoming)
                    return@withContext
                }
            }
            if (next >= 0) {
                val shown = handler.queueData.value?.data?.listTracks.orEmpty().size - ahead.size + next
                handler.playMediaItemInMediaSource(shown)
                handler.player.playWhenReady = playWhenReady
                withTimeoutOrNull(PLAY_SETTLE_TIMEOUT_MS) { handler.nowPlaying.first { it?.songId() == info.id } }
                handler.syncUpcoming(upcoming)
                return@withContext
            }
            handler.setQueueData(
                QueueData.Data(listTracks = ordered.map { it.toTrack() }, firstPlayedTrack = info.toTrack(), playlistType = PlaylistType.PLAYLIST),
            )
            handler.clearMediaItems()
            handler.addMediaItem(ordered.first().toRoomMediaItem(), playWhenReady = playWhenReady)
            val rest = ordered.drop(1)
            if (rest.isNotEmpty()) handler.addMediaItemList(rest.map { it.toRoomMediaItem() })
            // Rebuilding restarts the track; if only the queue changed, put the playhead back.
            if (keepPosition > 0L) handler.player.seekTo(keepPosition)
        }
    }

    /**
     * A room track as a media item.
     *
     * `MERGING_DATA_TYPE.SONG` is set explicitly: inside a room every client must be on the same
     * rendition, and for listening together that rendition is audio. Leaving it to be inferred is
     * what produced video-with-no-sound on the guest.
     */
    private fun RoomTrack.toRoomMediaItem(): GenericMediaItem =
        GenericMediaItem(
            mediaId = id,
            uri = id,
            metadata =
                GenericMediaMetadata(
                    title = title,
                    artist = artist.ifBlank { null },
                    albumTitle = album.ifBlank { null },
                    artworkUri = thumbnail.ifBlank { null },
                    description = MERGING_DATA_TYPE.SONG,
                ),
            customCacheKey = id,
        )

    /** Added for Joseo: what the app's own queue screen shows of a room track. */
    private fun RoomTrack.toTrack(): Track =
        Track(
            album = null,
            artists = artist.split(", ").filter { it.isNotBlank() }.map { Artist(null, it) }.ifEmpty { listOf(Artist(null, "Joseo")) },
            duration = null,
            durationSeconds = (durationMs / 1000).toInt().takeIf { it > 0 },
            isAvailable = true,
            isExplicit = false,
            likeStatus = null,
            // Square, so the app reads it as a song and not as a video.
            thumbnails = thumbnail.ifBlank { null }?.let { listOf(Thumbnail(544, it, 544)) },
            title = title,
            videoId = id,
            videoType = null,
            category = null,
            feedbackTokens = null,
            resultType = null,
        )

    /**
     * Added for Joseo: brings a guest back when its player went somewhere else, with the skip button of
     * the notification or by reaching the end a moment early and going on.
     */
    private suspend fun bringStrayGuestBack() {
        handler.nowPlaying
            .map { it?.songId() }
            .distinctUntilChanged()
            .collectLatest { mine ->
                delay(STRAY_AFTER_MS)
                val room = repository.room.value
                val theirs = room.currentTrack ?: return@collectLatest
                if (mine == null || !room.inRoom || room.isHost || theirs.id == mine || applyingRemote) return@collectLatest
                Logger.i(TAG, "Guest is on $mine, the room on ${theirs.id}: going back")
                lastAppliedTrackId = null
                applyingRemote = true
                try {
                    playTrack(theirs, playWhenReady = room.isPlaying && handler.player.playWhenReady)
                } finally {
                    applyingRemote = false
                }
                repository.requestSync()
            }
    }

    // ─────────────────────────── host: publish what we do ───────────────────────────

    /**
     * Publishes what is ALREADY playing the moment we become host.
     *
     * Everything else here reacts to a *change* — a track transition, a play/pause. Someone who
     * was already listening and then opens a room produces neither, so without this the room has
     * no state at all and every guest sits in silence waiting for a command that only arrives if
     * the host happens to touch the transport.
     */
    private suspend fun publishCurrentStateOnJoin() {
        repository.room
            .map { it.inRoom && it.isHost }
            .distinctUntilChanged()
            .collect { isHosting -> if (isHosting) publishSnapshot() }
    }

    /**
     * Re-publishes for a guest who arrives later.
     *
     * The server keeps the room's last known state, but only what the host has told it; a guest
     * approved before the host's first command would otherwise join an empty room.
     */
    private suspend fun publishStateWhenSomeoneArrives() {
        repository.room
            .map { it.members.size }
            .distinctUntilChanged()
            .collect { count ->
                val state = repository.room.value
                if (state.inRoom && state.isHost && count > 1) publishSnapshot()
            }
    }

    /** Republishes the queue whenever the host's own queue changes. */
    private suspend fun publishQueueAsHost() {
        handler.queueData
            .map { it?.data?.listTracks?.map { t -> t.videoId }.orEmpty() }
            .combine((repository as ListenTogetherRepositoryImpl).queueInfoFlow, ::Pair)
            .distinctUntilChanged()
            // A change of queue arrives as several edits; the room only needs how it ends.
            .collectLatest {
                delay(QUEUE_SETTLE_MS)
                val state = repository.room.value
                if (!state.inRoom || !state.isHost || applyingRemote) return@collectLatest
                publishQueue()
            }
    }

    private fun publishQueue() {
        val tracks = upcomingInfo()
        session.sendQueue(tracks, repository.queueInfo.title)
        Logger.i(TAG, "Published queue of ${tracks.size} track(s)")
    }

    /**
     * Modified for Joseo: only what is still to come. The queue used to be read through a cast that
     * never succeeded (`QueueData` is not a `QueueData.Data`), so guests got no queue at all; sending
     * it whole would have them play the host's history after the current song.
     */
    private fun upcomingInfo(): List<TrackInfo> =
        handler
            .upcomingTracks()
            .take(MAX_SHARED_QUEUE)
            .map { it.toTrackInfo() }

    private fun publishSnapshot() {
        val item = handler.nowPlaying.value ?: return
        if (item.mediaId.isBlank()) return
        lastPublishedTrackId = item.songId()
        session.sendPlaybackAction(
            action = PlaybackActions.CHANGE_TRACK,
            trackId = item.songId(),
            position = handler.player.currentPosition,
            trackInfo = item.toTrackInfo(),
            queue = upcomingInfo(),
            queueTitle = repository.queueInfo.title,
        )
        // A second command, because change_track alone does not say whether it is running —
        // the server explicitly sets IsPlaying=false on a track change.
        val playing = handler.player.playWhenReady
        tell(if (playing) PlaybackActions.PLAY else PlaybackActions.PAUSE, handler.player.currentPosition, playing)
        Logger.i(TAG, "Published current state to the room: ${item.mediaId}")
    }

    private suspend fun publishTrackChangesAsHost() {
        handler.nowPlaying
            .filterNotNull()
            .distinctUntilChanged { old, new -> old.mediaId == new.mediaId }
            .collect { item ->
                val state = repository.room.value
                if (!state.inRoom || !state.isHost || applyingRemote) return@collect
                if (item.songId() == lastPublishedTrackId) return@collect
                lastPublishedTrackId = item.songId()
                Logger.i(TAG, "Host publishing track change: ${item.mediaId}")
                hostPace.songChanged(now())
                toldLine = null
                session.sendPlaybackAction(
                    action = PlaybackActions.CHANGE_TRACK,
                    trackId = item.songId(),
                    position = 0L,
                    trackInfo = item.toTrackInfo(),
                    queue = upcomingInfo(),
                    queueTitle = repository.queueInfo.title,
                )
                // change_track alone leaves the room paused: the server sets IsPlaying=false on
                // every track change. The host's own controlState does NOT change when one playing
                // track follows another, so nothing else would ever send this and guests would load
                // each new track and sit there stopped.
                //
                // Whether the host is actually going to play this, decided by WAITING rather than
                // by sampling. Reading playWhenReady inline was wrong twice over: it is false while
                // a next-track buffers, and false again for a moment while the player is rebuilt
                // for a track the host picked from a list — so the PLAY that guests depend on was
                // dropped on exactly the transitions it exists for. A host who is genuinely paused
                // simply never satisfies this and the room stays paused.
                val started =
                    withTimeoutOrNull(PLAY_SETTLE_TIMEOUT_MS) {
                        // playWhenReady, not isPlaying: the intent flips the moment the load path
                        // commits, while audible playback waits for the stream URL to resolve —
                        // which can take longer than any reasonable timeout. Waiting for audio here
                        // is why picking a track still left guests paused. Polled, because
                        // playWhenReady is a plain property with no flow behind it.
                        while (!handler.player.playWhenReady && !handler.player.isPlaying) {
                            delay(PLAY_SETTLE_POLL_MS)
                        }
                    } != null
                if (started) {
                    // Modified for Joseo: right after a change the player still answers with where the last
                    // song was, and guests were sent there and back.
                    val at = handler.player.currentPosition
                    tell(PlaybackActions.PLAY, if (hostPace.believes(now(), at)) at else 0L, playing = true)
                }
            }
    }

    private suspend fun publishPlayPauseAsHost() {
        handler.controlState
            .map { it.isPlaying }
            .distinctUntilChanged()
            .collect { isPlaying ->
                val state = repository.room.value
                if (!state.inRoom || !state.isHost || applyingRemote) return@collect
                // A host that merely buffers reports isPlaying=false, indistinguishable from a
                // user pause — and publishing it stops the WHOLE room on one device's hiccup.
                // playWhenReady carries the intent, so a dip where the two disagree is not news.
                val intent = handler.player.playWhenReady
                if (isPlaying != intent) return@collect
                Logger.i(TAG, "Host publishing ${if (intent) "PLAY" else "PAUSE"}")
                // tell() sends the trackId EMPTY on purpose. The server rejects a play/pause whose trackId
                // does not match the track it is holding ("stale_track") and drops it silently; sending
                // nothing makes it fill in its own current track, which is always right.
                val at = handler.player.currentPosition
                val line = toldLine
                // Modified for Joseo: a song that finished loading reports "playing" again; it is no news
                // unless it is somewhere else, and keepPace tells that better.
                if (intent && line?.playing == true) return@collect
                tell(if (intent) PlaybackActions.PLAY else PlaybackActions.PAUSE, if (hostPace.believes(now(), at)) at else 0L, intent)
            }
    }

    // ─────────────────────────── the buffer barrier ───────────────────────────

    /**
     * Answers `buffer_ready` once the local player has the track the room is waiting on.
     *
     * Nobody in the room hears anything until every member answers, so a client that never sends
     * this silently freezes playback for everyone — including the host.
     */
    private suspend fun answerBufferBarrier() {
        repository.room
            .map { it.waitingFor to it.currentTrack?.id }
            .distinctUntilChanged()
            .collect { (waitingFor, trackId) ->
                val state = repository.room.value
                if (trackId.isNullOrBlank() || !state.inRoom) return@collect
                if (state.selfUserId !in waitingFor) return@collect
                // bufferedPercentage, not isPlaying: the barrier asks whether the track is loaded,
                // and playback is exactly what it is holding back.
                if (handler.player.bufferedPercentage >= READY_BUFFER_PERCENT) {
                    session.reportBufferReady(trackId)
                }
            }
    }

    private fun RoomTrack.toProtocol(): TrackInfo =
        TrackInfo(
            id = id,
            title = title,
            artist = artist,
            album = album,
            duration = durationMs,
            thumbnail = thumbnail,
        )

    private fun Track.toTrackInfo(): TrackInfo =
        TrackInfo(
            id = videoId,
            title = title,
            artist = artists?.joinToString(", ") { it.name }.orEmpty(),
            album = album?.name.orEmpty(),
            duration = (durationSeconds?.toLong() ?: 0L) * 1000L,
            thumbnail = thumbnails?.lastOrNull()?.url.orEmpty(),
            suggestedBy = repository.queueInfo.askedBy[videoId].orEmpty(),
        )

    /** The room carries a videoId plus display metadata; the guest resolves its own stream. */
    private fun GenericMediaItem.toTrackInfo(): TrackInfo =
        TrackInfo(
            id = songId(),
            title = metadata.title.orEmpty(),
            artist = metadata.artist.orEmpty(),
            album = metadata.albumTitle.orEmpty(),
            duration = handler.player.duration.coerceAtLeast(0L),
            thumbnail = metadata.artworkUri.orEmpty(),
            suggestedBy = repository.queueInfo.askedBy[songId()].orEmpty(),
        )

    private companion object {
        /** Monotonic reference for telling a seek apart from ordinary playback advancing. */
        val PROCESS_START = TimeSource.Monotonic.markNow()

        const val READY_BUFFER_PERCENT = 5

        // Added for Joseo.
        const val QUEUE_SETTLE_MS = 600L
        const val PACE_EVERY_MS = 250L
        const val IDLE_EVERY_MS = 2_000L

        /** The room's line leaping by more than this is the host moving the song, not a gap to walk off. */
        const val MOVED_MS = 2_500L
        const val LET_IT_END_MS = 1_500L
        const val END_MARGIN_MS = 3_000L
        const val STRAY_AFTER_MS = 6_000L
        const val RESUME_SYNC_EVERY_MS = 8_000L
        const val MAX_SHARED_QUEUE = 60
    }
}
