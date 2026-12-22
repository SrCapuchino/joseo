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
import com.maxrave.domain.data.model.comments.YouTubeComment
import com.maxrave.domain.repository.SongRepository
import com.maxrave.domain.utils.Resource
import com.maxrave.logger.Logger
import com.maxrave.simpmusic.viewModel.base.BaseViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A track's waveform: one level per 1 / WAVEFORM_BARS_PER_SECOND seconds, each 0..1. */
class TrackWaveform(
    val videoId: String,
    val bars: FloatArray,
    val isComplete: Boolean = false,
)

/**
 * What the SoundCloud Now Playing style draws beyond the shared contract, for the track on screen:
 * its waveform and its comments (the ones naming a moment float over the waveform).
 *
 * Loading is driven by the screen ([load]) rather than by the player, so nothing is decoded or
 * fetched while the player is closed or another style is in use.
 */
class SoundCloudPlayerViewModel(
    private val songRepository: SongRepository,
) : BaseViewModel() {
    private val _waveform = MutableStateFlow<TrackWaveform?>(null)
    val waveform: StateFlow<TrackWaveform?> = _waveform.asStateFlow()

    private var waveformVideoId: String? = null
    private var waveformJob: Job? = null

    /** Loads [videoId]'s waveform and comments. Reopening the player on the same track reuses them. */
    fun load(videoId: String) {
        if (videoId.isBlank()) return
        loadWaveform(videoId)
        // Modified for Musiquita: comments are never fetched.
    }

    /**
     * The track is asked for the moment it shows up, which is often before the player has resolved its
     * stream: the format stored for it can still be a previous session's, already refused (403), and the
     * fresh one lands a second or so later. So a miss is asked again a few times while the track is
     * still on screen, and a track came back to without a waveform is tried afresh.
     */
    private fun loadWaveform(videoId: String) {
        if (_waveform.value?.let { it.videoId == videoId && it.isComplete } == true) return
        if (videoId == waveformVideoId && waveformJob?.isActive == true) return
        waveformVideoId = videoId
        waveformJob?.cancel()
        if (_waveform.value?.videoId != videoId) _waveform.value = TrackWaveform(videoId, floatArrayOf())
        waveformJob =
            viewModelScope.launch {
                WAVEFORM_ATTEMPT_DELAYS_MS.forEachIndexed { attempt, wait ->
                    delay(wait)
                    val bars =
                        try {
                            withContext(Dispatchers.IO) {
                                val loadingContext = currentCoroutineContext()
                                mediaPlayerHandler.player.loadWaveform(videoId) { partial ->
                                    if (partial.isNotEmpty()) {
                                        // A retry restarts decoding at zero; retain the longer prefix
                                        // already visible until the new pass catches up.
                                        _waveform.update { previous ->
                                            if (!loadingContext.isActive || previous == null || previous.videoId != videoId || partial.size < previous.bars.size) {
                                                previous
                                            } else {
                                                TrackWaveform(videoId, partial)
                                            }
                                        }
                                    }
                                }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Logger.w(tag, "Waveform for $videoId threw: ${e.message}")
                            null
                        }
                    if (bars != null && bars.isNotEmpty()) {
                        _waveform.value = TrackWaveform(videoId, bars, isComplete = true)
                        return@launch
                    }
                    Logger.d(tag, "No waveform for $videoId yet, attempt ${attempt + 1} of ${WAVEFORM_ATTEMPT_DELAYS_MS.size}")
                }
                Logger.w(tag, "Gave up on a waveform for $videoId after ${WAVEFORM_ATTEMPT_DELAYS_MS.size} attempts")
            }
    }

    private companion object {
        // Right away, then while the player resolves the stream (it took 1.3 s in the case that
        // showed this up), then twice more for a slow extraction.
        val WAVEFORM_ATTEMPT_DELAYS_MS = listOf(0L, 3_000L, 8_000L, 20_000L)
    }
}
