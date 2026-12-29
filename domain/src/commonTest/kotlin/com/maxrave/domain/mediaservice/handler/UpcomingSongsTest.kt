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

package com.maxrave.domain.mediaservice.handler

import kotlin.test.Test
import kotlin.test.assertEquals

class UpcomingSongsTest {
    /** The queue after the new songs went in at the end and the old ones out, wherever the listener is by then. */
    private fun edited(
        queue: List<String>,
        old: Int,
        added: Int,
        playing: Int,
    ) = queue.toMutableList().apply { oldOnesToRemove(size, old, added, playing).forEach { removeAt(it) } }

    // Playing a; b and c stay; x, y and z make way for 1 and 2.
    private val queue = listOf("a", "b", "c", "x", "y", "z", "1", "2")

    @Test
    fun theOldOnesGiveWayToTheNew() {
        assertEquals(listOf("a", "b", "c", "1", "2"), edited(queue, old = 3, added = 2, playing = 0))
    }

    @Test
    fun skippingMeanwhileKeepsTheSongThatPlays() {
        assertEquals(listOf("a", "b", "c", "x", "y", "1", "2"), edited(queue, old = 3, added = 2, playing = 4))
        assertEquals(queue, edited(queue, old = 3, added = 2, playing = 6), "already among the new ones")
    }

    @Test
    fun aHistoryTrimmedMeanwhileShiftsNothing() {
        assertEquals(listOf("c", "1", "2"), edited(queue.drop(2), old = 3, added = 2, playing = 0))
    }

    @Test
    fun withNothingNewOnlyTheOldOnesGo() {
        assertEquals(listOf("a", "b"), edited(listOf("a", "b", "x"), old = 1, added = 0, playing = 0))
        assertEquals(listOf("a"), edited(listOf("a"), old = 0, added = 0, playing = 0))
    }
}
