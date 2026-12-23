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

import com.maxrave.domain.data.model.browse.album.Track
import kotlin.random.Random

// Added for Joseo.

/** Picks what a room hears when nobody asks for anything. Holds no state of the player. */
class SalaMezcla(
    private val random: Random = Random.Default,
) {
    /**
     * [count] songs out of everyone's [tastes], one person after another so nobody takes over, with one
     * of [discoveries] every third song. With no tastes it is all discoveries. Never one of [heard] nor
     * the same artist twice in a row, starting from [lastArtist].
     */
    fun pick(
        count: Int,
        tastes: Map<String, List<Track>>,
        discoveries: List<Track>,
        heard: Set<String>,
        lastArtist: String? = null,
    ): List<Track> {
        val used = heard.toMutableSet()
        val people =
            tastes.values
                .map { it.shuffled(random).toMutableList() }
                .filter { it.isNotEmpty() }
                .shuffled(random)
        val fresh = discoveries.toMutableList()
        val picked = mutableListOf<Track>()
        var turn = 0
        var artist = lastArtist

        fun take(from: MutableList<Track>): Track? {
            from.removeAll { it.videoId in used }
            val at = from.indexOfFirst { it.mainArtist() != artist || artist == null }.takeIf { it >= 0 } ?: return null
            return from.removeAt(at)
        }

        while (picked.size < count) {
            val wantsFresh = people.isEmpty() || picked.size % 3 == 2
            val song =
                (if (wantsFresh) take(fresh) else null)
                    ?: people.indices.firstNotNullOfOrNull { step -> take(people[(turn + step) % people.size]) }
                    ?: take(fresh)
                    // Only one artist is left: better twice in a row than silence.
                    ?: (people.flatten() + fresh).firstOrNull { it.videoId !in used }
                    ?: break
            if (!wantsFresh) turn++
            used += song.videoId
            artist = song.mainArtist()
            picked += song
        }
        return picked
    }
}

internal fun Track.mainArtist(): String? =
    artists
        ?.firstOrNull()
        ?.name
        ?.trim()
        ?.lowercase()
        ?.ifBlank { null }
