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

package com.maxrave.data.mediaservice

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

class UpcomingLinksTest {
    private val queue = (0..20).map { "s$it" }
    private val state = MutableStateFlow(PlayingNow(true, "s0", queue))
    private val asked = mutableListOf<String>()
    private var running = 0
    private var mostAtOnce = 0

    private fun links(
        ready: Set<String> = emptySet(),
        broken: Set<String> = emptySet(),
        allowed: Boolean = true,
        rest: Duration = 1.hours,
    ) = UpcomingLinks(
        state = state,
        next = { queue.drop(queue.indexOf(state.value.current) + 1) },
        isReady = { it in ready || (it in asked && it !in broken) },
        prepare = {
            mostAtOnce = maxOf(mostAtOnce, ++running)
            try {
                asked += it
                delay(5)
                it !in broken
            } finally {
                running--
            }
        },
        allowed = { allowed },
        settle = 60.milliseconds,
        pause = 1.milliseconds,
        rest = rest,
    )

    private fun play(
        links: UpcomingLinks,
        script: suspend () -> Unit = { delay(500) },
    ) = runBlocking {
        val job = launch { links.run() }
        script()
        job.cancel()
    }

    private fun song(n: Int) {
        state.value = state.value.copy(current = "s$n")
    }

    @Test
    fun `asks for the third to the eighth, in order and one at a time`() {
        play(links())
        assertEquals((3..8).map { "s$it" }, asked)
        assertEquals(1, mostAtOnce)
    }

    @Test
    fun `one more per song once they are ready`() {
        play(links()) {
            delay(500)
            song(1)
            delay(300)
        }
        assertEquals((3..9).map { "s$it" }, asked)
    }

    @Test
    fun `skipping quickly asks for nothing until it stops`() {
        play(links()) {
            for (n in 1..5) {
                song(n)
                delay(10)
            }
            delay(500)
        }
        assertEquals((8..13).map { "s$it" }, asked)
        assertEquals(1, mostAtOnce)
    }

    @Test
    fun `leaves alone what is ready`() {
        play(links(ready = setOf("s3", "s5", "s8")))
        assertEquals(listOf("s4", "s6", "s7"), asked)
    }

    @Test
    fun `stops after two failures in a row, also for the next song`() {
        play(links(broken = queue.toSet())) {
            delay(300)
            song(1)
            delay(300)
        }
        assertEquals(listOf("s3", "s4"), asked)
    }

    @Test
    fun `one bad song does not stop the rest and is not asked again`() {
        play(links(broken = setOf("s4"))) {
            delay(400)
            song(1)
            delay(300)
        }
        assertEquals((3..9).map { "s$it" }, asked)
    }

    @Test
    fun `tries again after the rest`() {
        play(links(broken = queue.toSet(), rest = 50.milliseconds)) {
            delay(250)
            song(1)
            delay(300)
        }
        assertEquals(listOf("s3", "s4", "s4", "s5"), asked)
    }

    @Test
    fun `asks for nothing while paused or with downloaded music only`() {
        play(links(allowed = false)) { delay(200) }
        state.value = state.value.copy(playing = false)
        play(links()) { delay(200) }
        assertEquals(emptyList(), asked)
    }
}
