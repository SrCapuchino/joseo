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

package com.simpmusic.media_jvm.mpv

import com.maxrave.common.MERGING_DATA_TYPE
import com.maxrave.domain.manager.DataStoreManager
import com.maxrave.domain.repository.StreamRepository
import com.maxrave.logger.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.lastOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Normalize volume" on the computer, which the phone does with Android's LoudnessEnhancer. YouTube says
 * how loud each song is against its own target, and mpv's `volume-gain` takes the loud ones down, one
 * gain per song, so both songs of a crossfade keep their own.
 */
internal class EvenVolume(
    private val scope: CoroutineScope,
    private val settings: DataStoreManager,
    private val streams: StreamRepository,
    private val liveHandles: ((MpvPlayer) -> Unit) -> Unit,
) {
    @Volatile
    private var enabled = false

    fun start() {
        scope.launch {
            settings.normalizeVolume.map { it == DataStoreManager.TRUE }.distinctUntilChanged().collect { on ->
                enabled = on
                liveHandles { handle -> handle.songId?.let { apply(handle, it) } }
            }
        }
    }

    /** Called when [handle] is made for a song, before it is heard: the figure is a row in the database. */
    fun apply(
        handle: MpvPlayer,
        songId: String,
    ) {
        handle.songId = songId
        scope.launch {
            val gain = if (enabled) gainOf(withContext(Dispatchers.IO) { loudnessOf(songId) }) else 0.0
            handle.setGain(gain)
            if (enabled) Logger.i("EvenVolume", "$songId: $gain dB")
        }
    }

    /** Played as a video, a song keeps its figures under a name of their own. */
    private suspend fun loudnessOf(songId: String): Float? =
        runCatching {
            streams.getNewFormat(songId).lastOrNull()?.loudnessDb
                ?: streams.getNewFormat("${MERGING_DATA_TYPE.VIDEO}$songId").lastOrNull()?.loudnessDb
        }.getOrNull()

    companion object {
        /**
         * Every song louder than this comes down to it. Under YouTube's own target (0), where most songs
         * already are, because quieter ones are never raised: that would clip their peaks.
         */
        private const val TARGET_DB = -6.0
        private const val MOST_DB = -18.0

        /** What most songs measure, for one YouTube says nothing about: at full level it would stand out. */
        private const val USUAL_DB = -1.0

        fun gainOf(loudnessDb: Float?): Double {
            val loudness = loudnessDb?.toDouble()?.takeIf { it.isFinite() && it in -40.0..20.0 } ?: USUAL_DB
            return (TARGET_DB - loudness).coerceIn(MOST_DB, 0.0)
        }
    }
}
