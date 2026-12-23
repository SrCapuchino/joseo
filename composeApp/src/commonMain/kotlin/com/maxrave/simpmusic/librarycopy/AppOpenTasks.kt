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

package com.maxrave.simpmusic.librarycopy

import com.maxrave.domain.repository.LibraryCopyRepository
import com.maxrave.domain.repository.StreamRepository
import com.maxrave.logger.Logger
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Long enough for Home to be drawn, short enough to be done before most people have picked a song. */
private val WARM_UP_AFTER = 700.milliseconds
private val COPY_AFTER = 15.seconds

/** YouTube's player is asked for again after half an hour, so a later return warms it up again. */
private val WARM_UP_EVERY = 30.minutes

/** What Joseo does by itself when it comes to the screen. Outlives the screen, and never disturbs it. */
class AppOpenTasks(
    private val streams: StreamRepository,
    private val libraryCopy: LibraryCopyRepository,
) {
    private val scope =
        CoroutineScope(
            SupervisorJob() + Dispatchers.Default +
                CoroutineExceptionHandler { _, e -> Logger.w("AppOpenTasks", "Failed: ${e::class.simpleName}") },
        )
    private var warmedUp: TimeSource.Monotonic.ValueTimeMark? = null

    /** Call it every time the app comes to the screen, from the main thread. */
    fun run() {
        if (warmedUp?.let { it.elapsedNow() < WARM_UP_EVERY } != true) {
            warmedUp = TimeSource.Monotonic.markNow()
            scope.launch {
                delay(WARM_UP_AFTER)
                streams.warmUp()
            }
        }
        scope.launch {
            delay(COPY_AFTER)
            libraryCopy.save()
        }
    }
}
