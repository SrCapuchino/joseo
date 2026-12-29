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

package com.maxrave.simpmusic.utils

import com.maxrave.domain.data.model.streams.TimeLine
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class ScreenClockTest {
    private fun at(
        ms: Long,
        loading: Boolean = false,
        crossfading: Boolean = false,
    ) = TimeLine(ms, 200_000, 0, loading, crossfading)

    private fun shown(vararg ticks: TimeLine) = runBlocking { ticks.toList().asFlow().atScreenPace().toList() }

    @Test
    fun aSecondOfMusicIsDrawnFourTimesInsteadOfTwenty() {
        val second = (0L until 1_000L step 50).map { at(10_000 + it) }.toTypedArray()
        assertEquals(20, second.size)
        assertEquals(listOf(10_000L, 10_250L, 10_500L, 10_750L), shown(*second).map { it.current })
    }

    @Test
    fun whatIsNotThePositionComesThroughAtOnce() {
        val ticks = arrayOf(at(1_000), at(1_050, loading = true), at(1_100, loading = true), at(1_150, crossfading = true))
        assertEquals(listOf(1_000L, 1_050L, 1_150L), shown(*ticks).map { it.current })
    }

    @Test
    fun goingBackIsAlwaysShown() {
        assertEquals(listOf(1_200L, 1_010L), shown(at(1_200), at(1_010)).map { it.current })
    }
}
