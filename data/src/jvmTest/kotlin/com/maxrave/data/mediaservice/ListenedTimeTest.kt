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


package com.maxrave.data.mediaservice

import kotlin.test.Test
import kotlin.test.assertEquals

// Added for Joseo.
class ListenedTimeTest {
    private fun listen(vararg positions: Long) = ListenedTime().run { positions.forEach { onPosition(it) }; take() }

    @Test
    fun addsUpWhatSounds() = assertEquals(3_000, listen(0, 500, 500, 1_000, 2_000, 3_000))

    @Test
    fun aSeekIsNotListening() = assertEquals(2_000, listen(0, 1_000, 150_000, 151_000, 20_000))

    @Test
    fun thePreviousSongsPositionDoesNotCount() = assertEquals(1_000, listen(240_000, 0, 1_000))

    @Test
    fun startsAgainWithEachSong() {
        val time = ListenedTime()
        listOf(0L, 1_000, 2_000).forEach(time::onPosition)
        assertEquals(2_000, time.take())
        listOf(2_500L, 0, 700).forEach(time::onPosition)
        assertEquals(700, time.take())
    }
}
