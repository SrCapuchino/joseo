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

package com.maxrave.data.devices

import com.maxrave.common.Config.RECOVER_TRACK_QUEUE
import com.maxrave.domain.mediaservice.handler.MediaPlayerHandler
import com.maxrave.domain.mediaservice.handler.PlayerEvent
import com.maxrave.domain.mediaservice.handler.playingId
import com.maxrave.domain.mediaservice.handler.songId
import com.maxrave.domain.data.player.PlayerConstants
import com.maxrave.domain.repository.ListenTogetherRepository
import com.maxrave.domain.utils.toTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/** Tells a song that started where it was asked to from one that started from the beginning. */
internal class StartWatch(
    private val wanted: Long,
) {
    enum class Seen { NOT_YET, FINE, FROM_THE_TOP }

    private var well = 0

    fun look(
        playing: Boolean,
        position: Long,
    ): Seen {
        if (!playing || position <= 0) return Seen.NOT_YET
        if (position < wanted - FAR_MS && position < FAR_MS) return Seen.FROM_THE_TOP
        // The player says it is where it was asked to be until it has looked, so once is not enough.
        well++
        return if (well * EVERY_MS >= SURE_MS) Seen.FINE else Seen.NOT_YET
    }

    companion object {
        const val EVERY_MS = 50L
        private const val SURE_MS = 2_000L
        private const val FAR_MS = 5_000L
    }
}

/** [DevicePlayer] over the app's own player. Only asks it for things every screen asks for. */
internal class HandlerDevicePlayer(
    private val handler: MediaPlayerHandler,
    private val rooms: ListenTogetherRepository,
    private val scope: CoroutineScope,
) : DevicePlayer {
    private var watching: Job? = null

    override val inRoom: Boolean get() = rooms.room.value.inRoom

    override val changes: Flow<Any?> =
        combine(
            handler.nowPlaying.map { it?.mediaId },
            handler.controlState.map { it.isPlaying },
            handler.queueData.map { it?.data?.listTracks?.map { track -> track.videoId } },
            rooms.room.map { it.inRoom },
        ) { song, playing, queue, room -> listOf(song, playing, queue, room) }.distinctUntilChanged()

    override suspend fun now(): DevicePlayer.Playing? =
        withContext(Dispatchers.Main) {
            val id = handler.playingId() ?: return@withContext null
            val player = handler.player
            if (player.mediaItemCount == 0) return@withContext null
            val state = handler.nowPlayingState.value
            val track =
                handler.queueData.value
                    ?.data
                    ?.listTracks
                    ?.firstOrNull { it.videoId == id }
                    ?: state.songEntity?.takeIf { it.videoId == id }?.toTrack()
                    ?: return@withContext null
            DevicePlayer.Playing(
                song = track.toLiveSong(),
                playing = player.playWhenReady && player.playbackState != PlayerConstants.STATE_ENDED && player.playbackState != PlayerConstants.STATE_IDLE,
                position = player.currentPosition.coerceAtLeast(0),
                length = player.duration.takeIf { it > 0 } ?: ((track.durationSeconds ?: 0) * 1000L),
            )
        }

    override suspend fun queue(): LiveQueue? =
        withContext(Dispatchers.Main) {
            handler.queueData.value
                ?.data
                ?.takeIf { it.listTracks.isNotEmpty() }
                ?.let { it to handler.currentOrderIndex() }
        }?.let { (queue, playing) -> withContext(Dispatchers.Default) { queue.toLiveQueue(playing) } }

    /**
     * The song goes in first, paused and moved to its second, and only then sounds and gets its queue: the
     * way the saved queue comes back when the app opens. Started the way a tap does, its beginning is heard.
     */
    override suspend fun play(
        queue: LiveQueue,
        place: Int,
        position: Long,
        playing: Boolean,
    ): Boolean =
        withContext(Dispatchers.Main) {
            val data = queue.toQueueData(place)
            val song = data.firstPlayedTrack ?: return@withContext false
            val player = handler.player
            // The queue comes in the order it was going to play.
            if (player.shuffleModeEnabled) handler.onPlayerEvent(PlayerEvent.Shuffle)
            handler.clearMediaItems()
            withTimeoutOrNull(LOAD_WAIT) { while (player.mediaItemCount > 0) delay(STEP_MS) }
            handler.setQueueData(data)
            handler.loadMediaItem(song, RECOVER_TRACK_QUEUE, place)
            val loaded =
                withTimeoutOrNull(LOAD_WAIT) {
                    while (player.mediaItemCount == 0 || player.currentMediaItem?.songId() != song.videoId) delay(STEP_MS)
                    true
                } ?: return@withContext false
            if (playing) player.playWhenReady = true
            watching?.cancel()
            if (position > WORTH_MOVING_MS) {
                player.seekTo(0, position)
                if (playing) watching = scope.launch(Dispatchers.Main) { makeSure(song.videoId, position) }
            }
            handler.loadPlaylistOrAlbum(place)
            loaded
        }

    /**
     * The computer's player moves a song a tenth of a second after asking for it, and forgets about it when
     * the song had not opened yet: it starts from the beginning. Seen here, it is moved once more.
     */
    private suspend fun makeSure(
        id: String,
        position: Long,
    ) {
        val start = StartWatch(position)
        withTimeoutOrNull(START_WAIT) {
            while (true) {
                delay(StartWatch.EVERY_MS)
                if (handler.playingId() != id) return@withTimeoutOrNull
                when (start.look(handler.player.isPlaying, handler.player.currentPosition)) {
                    StartWatch.Seen.NOT_YET -> {
                        Unit
                    }

                    StartWatch.Seen.FINE -> {
                        return@withTimeoutOrNull
                    }

                    StartWatch.Seen.FROM_THE_TOP -> {
                        handler.player.seekTo(position)
                        return@withTimeoutOrNull
                    }
                }
            }
        }
    }

    override suspend fun order(kind: OrderKind) =
        withContext(Dispatchers.Main) {
            when (kind) {
                OrderKind.PLAY -> handler.player.play()
                OrderKind.PAUSE -> handler.player.pause()
                OrderKind.NEXT -> handler.onPlayerEvent(PlayerEvent.Next)
                OrderKind.PREVIOUS -> handler.onPlayerEvent(PlayerEvent.Previous)
                OrderKind.PING, OrderKind.TAKE -> Unit
            }
        }

    private companion object {
        val LOAD_WAIT = 4.seconds
        val START_WAIT = 30.seconds
        const val STEP_MS = 20L
        const val WORTH_MOVING_MS = 3_000L
    }
}
