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

/**
 * Remembers which way of asking for songs is working, so each one does not go through the ways that
 * just failed before it reaches the good one.
 *
 * Signed in, a song is asked for with the login (twice, by the two decoders) and then without it. Where
 * YouTube serves this account's links no more than the others', every song paid for all three: 4.5 s
 * each on the owner's PC (2026-12-23), 50 of its 52 links coming from the last. After [TIMES] songs in a
 * row like that the last way goes first for [KEEP]; the others stay behind it, and one failure puts the
 * login first again.
 */
internal class RouteMemory(
    private val clock: TimeSource = TimeSource.Monotonic,
) {
    @Volatile
    private var inARow = 0

    @Volatile
    private var until: TimeMark? = null

    /** True when the way without the login should be tried first. */
    fun stockFirst(): Boolean = until?.hasNotPassedNow() == true

    /** The login brought links that play. */
    fun signedInWorked() = forget()

    /** The login brought nothing and the way without it did. */
    fun onlyStockWorked() {
        if (++inARow >= TIMES) until = clock.markNow() + KEEP
    }

    /** The way without the login, tried first, brought nothing. */
    fun stockFailed() = forget()

    private fun forget() {
        inARow = 0
        until = null
    }

    companion object {
        const val TIMES = 2
        val KEEP: Duration = 30.minutes
    }
}
