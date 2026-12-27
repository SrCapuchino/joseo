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

package com.maxrave.simpmusic.sala

// Added for Joseo.

/**
 * What was asked for in a room, taking turns: a song of one, a song of the other. Whoever has waited
 * longest goes next, starting from who asked for the song sounding ([last]), so a whole playlist does not
 * leave the rest waiting for hours. Each one's songs keep their order, except that a song asked for by
 * itself goes before the rest of that person's own playlist.
 */
internal fun <T> takingTurns(
    songs: List<T>,
    last: String?,
    by: (T) -> String,
    fromList: (T) -> Boolean,
): List<T> {
    val waiting = songs.groupBy(by).mapValues { (_, theirs) -> ArrayDeque(theirs.sortedBy(fromList)) }
    val lastTurn = mutableMapOf<String, Int>()
    if (last != null) lastTurn[last] = 0
    return List(songs.size) { turn ->
        // minBy keeps the first of equals: who asked first, when nobody has had a turn.
        val who = waiting.keys.filter { waiting.getValue(it).isNotEmpty() }.minBy { lastTurn[it] ?: -1 }
        lastTurn[who] = turn + 1
        waiting.getValue(who).removeFirst()
    }
}
