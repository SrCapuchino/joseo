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
package com.maxrave.kotlinytmusicscraper.extractor

import kotlin.concurrent.Volatile
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** The ways of asking for a song that come after the login. */
internal enum class SongRoute {
    /** PipePipe once more, without the login. */
    NO_LOGIN,

    /** BravePipe, the last one. */
    BRAVE,
}

/**
 * Remembers which way of asking for songs is working, so each one does not go through the ways that
 * just failed before it reaches the good one.
 *
 * Signed in, a song is asked for with the login (twice, by the two decoders), then without it, then with
 * BravePipe. Where YouTube refuses the first ones every song paid for all of them: on the owner's PC
 * 147 of 149 songs came from the last after some 4 s (2026-12-29). After [TIMES] songs in a row like that
 * the way that worked goes first for [KEEP]; the others stay behind it. When the time is up the login
 * gets one song to prove itself, and that one is enough to go back to the same way.
 */
internal class RouteMemory(
    private val clock: TimeSource = TimeSource.Monotonic,
) {
    private class Seen(
        val route: SongRoute,
        val inARow: Int,
        val until: TimeMark?,
    )

    // Replaced whole: two songs answering at once can at most miss one count.
    @Volatile
    private var seen: Seen? = null

    /** The way to try before the login, if any. */
    fun first(): SongRoute? = seen?.takeIf { it.until?.hasNotPassedNow() == true }?.route

    /** The login brought links that play. */
    fun signedInWorked() = forget()

    /** Everything before [route] brought nothing that plays, and [route] did. */
    fun onlyWorked(route: SongRoute) {
        val inARow = 1 + (seen?.takeIf { it.route == route }?.inARow ?: 0)
        seen = Seen(route, inARow, if (inARow >= TIMES) clock.markNow() + KEEP else null)
    }

    /** The way without the login, tried first, brought nothing. */
    fun noLoginFailed() = forget()

    private fun forget() {
        seen = null
    }

    companion object {
        const val TIMES = 2
        val KEEP: Duration = 30.minutes
    }
}
