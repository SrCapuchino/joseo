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
package com.maxrave.kotlinytmusicscraper.extractor

import com.maxrave.logger.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

// Added for Joseo: SimpMusic asks its extractors one after another, so a song whose first try fails or
// hangs waits for every try before the one that works. The tries here are the same ones, overlapped.

private const val TAG = "SongLinks"

/** The ways of getting a song's links, in the order they are worth trying. */
internal enum class LinkWay {
    /** PipePipe, deciphering on the device. */
    LOCAL,

    /** PipePipe, deciphering at api.pipepipe.dev. */
    REMOTE,

    /** BravePipe, which shares nothing with the two above. */
    OTHER,

    /** PipePipe asking the way SimpMusic does, without the login. Holds the other songs back, so it goes last. */
    STOCK,
}

internal sealed interface LinkAttempt {
    data class Found(
        val links: List<Pair<Int, String>>,
        val label: String,
    ) : LinkAttempt

    /** YouTube answered and said no: deciphering somewhere else would not change that. */
    data object Refused : LinkAttempt

    /** No answer, or links that do not work. */
    data object Failed : LinkAttempt
}

/**
 * Finds a song's links. A second way starts when the first fails or takes longer than [overlapAfterMs],
 * and the first one to answer wins. Two callers asking for the same song share one search.
 *
 * [scope] outlives every search: the attempts are blocking calls, and the losers must not hold up the winner.
 */
internal class SongLinks(
    private val scope: CoroutineScope,
    private val overlapAfterMs: Long = 2_500,
    private val signedIn: () -> Boolean,
    private val attempt: suspend (videoId: String, way: LinkWay) -> LinkAttempt,
) {
    private class Search(
        val links: Deferred<List<Pair<Int, String>>>,
        val startedAt: TimeMark,
    )

    private val mutex = Mutex()
    private val searches = HashMap<String, Search>()

    /** Starts looking now; a [find] that follows joins this search instead of starting its own. */
    fun prepare(videoId: String) {
        scope.launch { search(videoId) }
    }

    suspend fun find(videoId: String): List<Pair<Int, String>> {
        val search = search(videoId)
        val links = search.links.await()
        // Used once: a player that comes back for more does so because these links failed.
        mutex.withLock { if (searches[videoId] === search) searches.remove(videoId) }
        return links
    }

    private suspend fun search(videoId: String): Search =
        mutex.withLock {
            // One prepared and never asked for (a live broadcast) must not answer hours later.
            searches.entries.removeAll { it.value.startedAt.elapsedNow() > KEPT_FOR }
            searches.getOrPut(videoId) { Search(scope.async { race(videoId) }, TimeSource.Monotonic.markNow()) }
        }

    private suspend fun race(videoId: String): List<Pair<Int, String>> {
        val start = TimeSource.Monotonic.markNow()
        val answers = Channel<LinkAttempt>(Channel.UNLIMITED)
        // LOCAL is first, and may be asked a second time, so what is left is kept apart from it.
        val left = mutableListOf(LinkWay.OTHER, LinkWay.REMOTE)
        var pending = 0
        val tried = mutableListOf<LinkWay>()

        fun launch(way: LinkWay) {
            left.remove(way)
            tried += way
            pending++
            scope.launch {
                answers.send(
                    try {
                        attempt(videoId, way)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        Logger.w(TAG, "$videoId: $way failed: ${e.message}")
                        LinkAttempt.Failed
                    },
                )
            }
        }

        launch(LinkWay.LOCAL)
        while (true) {
            val answer = if (left.isEmpty()) answers.receive() else withTimeoutOrNull(overlapAfterMs) { answers.receive() }
            when (answer) {
                null -> launch(left.first())
                is LinkAttempt.Found -> {
                    Logger.i(TAG, "$videoId: ${answer.label} in ${start.elapsedNow().inWholeMilliseconds} ms, asked $tried")
                    return answer.links
                }
                LinkAttempt.Refused, LinkAttempt.Failed -> {
                    pending--
                    if (LinkWay.REMOTE in left) {
                        // A refusal is asked again the quick way; for anything else the deciphering is suspect.
                        if (answer == LinkAttempt.Refused) {
                            left.remove(LinkWay.REMOTE)
                            launch(LinkWay.LOCAL)
                        } else {
                            launch(LinkWay.REMOTE)
                        }
                    }
                    if (LinkWay.OTHER in left) launch(LinkWay.OTHER)
                    if (pending == 0) {
                        if (LinkWay.STOCK in tried || !signedIn()) {
                            Logger.w(TAG, "$videoId: nothing in ${start.elapsedNow().inWholeMilliseconds} ms, asked $tried")
                            return emptyList()
                        }
                        launch(LinkWay.STOCK)
                    }
                }
            }
        }
    }

    private companion object {
        val KEPT_FOR = 2.minutes
    }
}
