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

package com.maxrave.data.mediaservice

import com.maxrave.domain.data.player.PlayerConstants
import com.maxrave.domain.mediaservice.player.MediaPlayerInterface
import kotlin.concurrent.Volatile

/**
 * Tells whether a track change ends a real listen, so that Analytics does not count a song nobody
 * heard: the queue restored at startup, or a paused seek, publishes a position without playing (#2782).
 */
internal class HeardTrack(
    private val player: MediaPlayerInterface,
) {
    @Volatile
    private var heard = false

    // Added for Joseo.
    private val listened = ListenedTime()

    /** How much of the track that has just ended was heard. */
    @Volatile
    var lastListenMs: Long = 0
        private set

    /** From the handler's progress loop, which also runs while a track that was asked to play still loads. */
    fun onTick() {
        if (!player.isPlaying) return
        heard = true
        listened.onPosition(player.currentPosition)
    }

    /**
     * True when the track before was played and is now over. The same track loaded again (the restored
     * queue, a retry after an error, a Cast handoff) goes on with the same listen, unless Repeat starts it over.
     */
    fun onTransition(
        fromMediaId: String,
        toMediaId: String?,
    ): Boolean {
        val startsOver =
            when (player.repeatMode) {
                PlayerConstants.REPEAT_MODE_ONE -> true
                PlayerConstants.REPEAT_MODE_ALL -> player.mediaItemCount == 1
                else -> false
            }
        if (toMediaId == fromMediaId && !startsOver) return false
        lastListenMs = listened.take()
        return heard.also { heard = false }
    }
}

/**
 * Added for Joseo: the time a track has really sounded, out of the positions seen while it plays. Only
 * steps forward of a few seconds count, so neither a seek nor the previous track's position, which a new
 * one reports for a moment, is taken for listening.
 */
internal class ListenedTime {
    private var total = 0L
    private var last = -1L

    fun onPosition(positionMs: Long) {
        val step = positionMs - last
        if (last >= 0 && step in 1..LONGEST_STEP_MS) total += step
        last = positionMs
    }

    fun take(): Long =
        total.also {
            total = 0
            last = -1
        }

    private companion object {
        /** The slowest tick, on a computer with the window hidden, is one second. */
        const val LONGEST_STEP_MS = 4_000L
    }
}
