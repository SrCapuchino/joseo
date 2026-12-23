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

package com.maxrave.data.repository

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

/** What a run of searches ended with. [unsearched] are the ones left when the service would not go on. */
internal class PacedResult<S, T>(
    val found: Map<S, T>,
    val unsearched: List<S>,
    val failures: Int,
    val lastFailure: Throwable?,
)

/**
 * Searches [items] at a walking pace: [parallelism] at a time, and no group sooner than [groupMillis]
 * after the one before. YouTube turns a connection away for a while when it asks too much too fast
 * (80 searches in 13 seconds did it, 2026-12-23), and that would take the user's own searches with it.
 *
 * When it does ([isRefusal]) nothing is insisted upon: the group waits for the next of [waits] and is
 * asked once more. Once they run out the rest is left unsearched.
 */
internal suspend fun <S, T : Any> searchPaced(
    items: List<S>,
    parallelism: Int,
    groupMillis: Long,
    waits: List<Long>,
    isRefusal: (Throwable) -> Boolean,
    search: suspend (S) -> Result<T?>,
    // Called from the caller's own coroutine, so a flow may emit from it.
    onProgress: suspend (done: Int, waiting: Boolean) -> Unit,
): PacedResult<S, T> {
    val found = LinkedHashMap<S, T>()
    var failures = 0
    var lastFailure: Throwable? = null
    var done = 0
    val pauses = waits.iterator()

    onProgress(0, false)
    for (group in items.chunked(parallelism)) {
        var pending = group
        while (pending.isNotEmpty()) {
            val answers =
                coroutineScope {
                    val pace = async { delay(groupMillis) }
                    val results = pending.map { item -> async { item to search(item) } }.awaitAll()
                    pace.await()
                    results
                }
            val refused = mutableListOf<S>()
            answers.forEach { (item, result) ->
                result
                    .onSuccess { match -> if (match != null) found[item] = match }
                    .onFailure { error ->
                        lastFailure = error
                        if (isRefusal(error)) refused += item else failures++
                    }
            }
            pending = refused
            if (refused.isEmpty()) break
            if (!pauses.hasNext()) {
                return PacedResult(found, refused + items.drop(done + group.size), failures, lastFailure)
            }
            onProgress(done, true)
            delay(pauses.next())
        }
        done += group.size
        onProgress(done, false)
    }
    return PacedResult(found, emptyList(), failures, lastFailure)
}
