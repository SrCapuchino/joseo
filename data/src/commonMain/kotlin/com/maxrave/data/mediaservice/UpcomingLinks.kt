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

package com.maxrave.data.mediaservice

import com.maxrave.domain.data.entities.DownloadState
import com.maxrave.domain.extension.now
import com.maxrave.domain.manager.DataStoreManager
import com.maxrave.domain.mediaservice.handler.MediaPlayerHandler
import com.maxrave.domain.data.player.LiveStreamRegistry
import com.maxrave.domain.repository.CacheRepository
import com.maxrave.domain.repository.SongRepository
import com.maxrave.domain.repository.StreamRepository
import com.maxrave.ktorext.network.AppNetwork
import com.maxrave.logger.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.lastOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** What is playing out of which queue. A change in any of it starts the wait over. */
internal data class PlayingNow(
    val playing: Boolean,
    val current: String?,
    val queue: List<String>,
)

/**
 * Has the links of the next songs in the queue ready, so skipping through them does not wait for YouTube.
 *
 * The player already prepares the next two whole; this looks up the links of the ones after them and
 * leaves them where the player always looks first. It never touches how a song is played: a link that
 * went stale is dropped there and asked for again, as ever.
 *
 * It asks for what would be asked for later anyway, and gently: only once a song has been playing for a
 * while, one song at a time, and not at all for a good while once YouTube stops answering. Looking songs
 * up in a hurry is what left phones without music on 2026-12-23.
 */
internal class UpcomingLinks(
    private val state: Flow<PlayingNow>,
    /** The songs after the current one, in the order Next follows. Read after the wait, once settled. */
    private val next: () -> List<String>,
    /** Nothing to look up: downloaded, or its link is still good. */
    private val isReady: suspend (videoId: String) -> Boolean,
    /** Looks the song's link up and keeps it. False when there was none to be had. */
    private val prepare: suspend (videoId: String) -> Boolean,
    private val allowed: () -> Boolean = { true },
    private val settle: Duration = 6.seconds,
    private val pause: Duration = 2.seconds,
    private val rest: Duration = 15.minutes,
) {
    private val refused = HashSet<String>()
    private var failures = 0
    private var restingUntil: TimeMark? = null

    suspend fun run() {
        // collectLatest ends the round under way before it starts another, so there is only ever one.
        state.distinctUntilChanged().collectLatest { now ->
            if (!now.playing || now.current == null) return@collectLatest
            delay(settle)
            try {
                round(now.current)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(TAG, "Round ended: ${e::class.simpleName}")
            }
        }
    }

    private suspend fun round(current: String) {
        for (id in next().take(AHEAD).drop(PLAYER_PREPARES).distinct()) {
            if (restingUntil?.hasNotPassedNow() == true || !allowed()) return
            if (restingUntil != null) {
                restingUntil = null
                refused.clear()
            }
            if (id == current || id in refused || isReady(id)) continue
            val found =
                try {
                    prepare(id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.w(TAG, "$id: ${e::class.simpleName}")
                    false
                }
            if (found) {
                failures = 0
                Logger.i(TAG, "$id is ready")
            } else {
                refused += id
                Logger.w(TAG, "$id has no link")
                if (++failures >= FAILURES_TO_REST) {
                    failures = 0
                    restingUntil = TimeSource.Monotonic.markNow() + rest
                    Logger.w(TAG, "Resting for $rest")
                }
            }
            delay(pause)
        }
    }

    companion object {
        private const val TAG = "UpcomingLinks"

        /** Songs after the current one that end up ready. */
        const val AHEAD = 8

        /** The ones the player prepares by itself (`maxPrecacheCount` in both adapters). */
        const val PLAYER_PREPARES = 2
        private const val FAILURES_TO_REST = 2
    }
}

/** Starts it for the life of the process, so it goes on with the screen off. */
internal fun MediaPlayerHandler.keepUpcomingLinksReady(
    scope: CoroutineScope,
    dataStoreManager: DataStoreManager,
    streamRepository: StreamRepository,
    songRepository: SongRepository,
    cacheRepository: CacheRepository,
) {
    val handler = this
    val links =
        UpcomingLinks(
            state =
                combine(
                    handler.controlState.map { it.isPlaying }.distinctUntilChanged(),
                    handler.nowPlaying.map { it?.mediaId }.distinctUntilChanged(),
                    handler.queueData.map { queue -> queue?.data?.listTracks.orEmpty().map { it.videoId } }.distinctUntilChanged(),
                ) { playing, current, queue -> PlayingNow(playing, current, queue) },
            next = {
                val position = handler.currentOrderIndex()
                val tracks = handler.queueData.value?.data?.listTracks.orEmpty()
                if (position < 0) emptyList() else tracks.drop(position + 1).take(UpcomingLinks.AHEAD).map { it.videoId }
            },
            isReady = { id ->
                val stored = streamRepository.getNewFormat(id).lastOrNull()
                LiveStreamRegistry.isLive(id) ||
                    (
                        stored?.audioUrl != null && stored.expiredTime > now() &&
                            streamRepository.storedFormatFitsNetwork(dataStoreManager, id, isVideo = false)
                    ) ||
                    songRepository.getSongById(id).firstOrNull()?.downloadState == DownloadState.STATE_DOWNLOADED ||
                    (
                        id in cacheRepository.getFullyCachedSongIds() &&
                            // One kept in a lower quality than chosen gets its link, and with it the better one.
                            !streamRepository.canSoundBetter(dataStoreManager, cacheRepository.cachedAudioItag(id))
                    )
            },
            // The same request the player would make when the song's turn came.
            prepare = { id -> streamRepository.getStream(dataStoreManager, id, isDownloading = false, isVideo = false).lastOrNull() != null },
            allowed = { !AppNetwork.current.offlineOnly },
        )
    scope.launch { links.run() }
}
