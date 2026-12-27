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

import kotlin.test.Test
import kotlin.test.assertEquals

// Added for Joseo.
class SalaTurnosTest {
    private val lists = setOf("a", "l", "m")

    /** "a1" is song 1 of a's playlist, "a!1" one asked for by itself. */
    private fun turns(
        songs: String,
        last: String? = null,
    ) = takingTurns(songs.split(" ").filter { it.isNotEmpty() }, last, by = { it.take(1) }, fromList = { "!" !in it }).joinToString(" ")

    @Test
    fun twoPlaylistsAlternate() {
        assertEquals("a1 l1 a2 l2 a3 l3", turns("a1 a2 a3 l1 l2 l3"))
        assertEquals("l1 a1 l2 a2 a3", turns("a1 a2 a3 l1 l2", last = "a"))
    }

    @Test
    fun threePeopleGoRound() {
        assertEquals("a1 l1 m1 a2 l2 m2 a3", turns("a1 a2 a3 l1 l2 m1 m2"))
    }

    @Test
    fun theLongerPlaylistGoesOnAlone() {
        assertEquals("a1 l1 a2 a3 a4", turns("a1 a2 a3 a4 l1"))
    }

    @Test
    fun aSongAskedForByItselfDoesNotWaitForTheirOwnPlaylist() {
        assertEquals("l1 a!1 l2 a1 a2", turns("a1 a2 l1 l2 a!1", last = "a"))
    }

    @Test
    fun orderingAgainChangesNothing() {
        val once = turns("a1 a2 a3 l1 l2 m1", last = "l")
        assertEquals(once, turns(once, last = "l"))
        // One song later, the turn goes on from where it was.
        assertEquals(once.split(" ").drop(1).joinToString(" "), turns(once.split(" ").drop(1).joinToString(" "), last = once.take(1)))
    }

    @Test
    fun nobodyAsking() = assertEquals("", turns(""))
}
