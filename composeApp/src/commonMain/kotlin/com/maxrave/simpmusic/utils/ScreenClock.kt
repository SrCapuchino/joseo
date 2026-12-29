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
package com.maxrave.simpmusic.utils

import com.maxrave.domain.data.model.streams.TimeLine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged

/** How often what shows the song's position is drawn again. A bar as wide as a phone moves a pixel or two in this time. */
internal const val SCREEN_STEP_MS = 250L

/**
 * The song's position at the pace the eye needs. The player publishes it twenty times a second, for the
 * lyrics, and whatever collected it was rebuilt and drawn as often, glass included, for as long as music
 * played. Everything else about the song (loading, its length, a crossfade) still comes through at once.
 */
internal fun Flow<TimeLine>.atScreenPace(stepMs: Long = SCREEN_STEP_MS): Flow<TimeLine> =
    distinctUntilChanged { shown, now -> looksTheSame(shown, now, stepMs) }

internal fun looksTheSame(
    shown: TimeLine,
    now: TimeLine,
    stepMs: Long,
): Boolean =
    shown.current.floorDiv(stepMs) == now.current.floorDiv(stepMs) &&
        // A step back is a seek or another song.
        now.current >= shown.current &&
        shown.copy(current = 0, bufferedPercent = 0) == now.copy(current = 0, bufferedPercent = 0)
