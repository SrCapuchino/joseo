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

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * One question at a time about the same thing: who asks while the answer is on its way waits for that
 * one instead of asking again.
 *
 * Skipping to a song that was being prepared used to drop the half-done lookup and start over, several
 * at once when skipping fast. Nothing is remembered: once answered, the next question asks again, so a
 * retry always gets a new link.
 */
internal class SharedLookup<K, V>(
    private val scope: CoroutineScope,
    /** A question older than this may be stuck, so it is not waited for: a new one is asked. */
    private val joinWithin: Duration = 15.seconds,
    private val clock: TimeSource = TimeSource.Monotonic,
) {
    private class Asked<V>(
        val answer: Deferred<V>,
        val since: kotlin.time.TimeMark,
    )

    private val lock = Mutex()
    private val asked = HashMap<K, Asked<V>>()

    suspend fun get(
        key: K,
        ask: suspend () -> V,
    ): V {
        val question =
            lock.withLock {
                asked[key]?.takeIf { it.since.elapsedNow() < joinWithin }
                    ?: start(key, ask)
            }
        return question.answer.await()
    }

    private fun start(
        key: K,
        ask: suspend () -> V,
    ): Asked<V> {
        val answer = CompletableDeferred<V>()
        val question = Asked(answer, clock.markNow())
        asked[key] = question
        // In a scope of its own: whoever asked first may leave, and the others still get the answer.
        scope.launch {
            val result = runCatching { ask() }
            lock.withLock { if (asked[key] === question) asked.remove(key) }
            result.fold(answer::complete, answer::completeExceptionally)
        }
        return question
    }
}
