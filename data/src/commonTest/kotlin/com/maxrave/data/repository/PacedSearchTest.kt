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

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.TimeSource

class PacedSearchTest {
    private class Refused : Exception()

    private fun run(
        items: List<Int>,
        waits: List<Long> = listOf(1L, 1L),
        progress: MutableList<Pair<Int, Boolean>> = mutableListOf(),
        groupMillis: Long = 0,
        search: (Int) -> Result<String?>,
    ) = runBlocking {
        searchPaced(items, 2, groupMillis, waits, { it is Refused }, search) { done, waiting -> progress += done to waiting }
    }

    @Test
    fun `finds what there is and tells failures from absences`() {
        val result = run((1..5).toList()) { if (it == 2) Result.success(null) else if (it == 3) Result.failure(IllegalStateException()) else Result.success("s$it") }
        assertEquals(mapOf(1 to "s1", 4 to "s4", 5 to "s5"), result.found)
        assertEquals(1, result.failures)
        assertTrue(result.unsearched.isEmpty())
    }

    @Test
    fun `waits and asks again only for what was refused`() {
        val asked = mutableListOf<Int>()
        val progress = mutableListOf<Pair<Int, Boolean>>()
        val result =
            run((1..4).toList(), progress = progress) {
                asked += it
                if (it == 3 && asked.count { n -> n == 3 } == 1) Result.failure(Refused()) else Result.success("s$it")
            }
        assertEquals(4, result.found.size)
        assertEquals(listOf(1, 2, 3, 3, 4), asked.sorted())
        assertEquals(listOf(0 to false, 2 to false, 2 to true, 4 to false), progress)
    }

    @Test
    fun `stops asking once the waits run out`() {
        val asked = mutableListOf<Int>()
        val result =
            run((1..100).toList()) {
                asked += it
                if (it > 2) Result.failure(Refused()) else Result.success("s$it")
            }
        assertEquals(setOf(1, 2), result.found.keys)
        assertEquals((3..100).toList(), result.unsearched.sorted())
        // Two songs, then one group asked three times: never a hundred refusals in a row.
        assertEquals(8, asked.size)
    }

    @Test
    fun `keeps its pace`() {
        val start = TimeSource.Monotonic.markNow()
        run((1..6).toList(), groupMillis = 60) { Result.success("s$it") }
        assertTrue(start.elapsedNow().inWholeMilliseconds >= 170)
    }
}
