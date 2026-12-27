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

package com.maxrave.data.listentogether

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

// Added for Joseo.
class RoomPaceTest {
    /** A player whose position is only renewed every [step] ms, as mpv's is, and that takes [seekCost] to move. */
    private class Guest(
        var real: Double,
        val step: Long,
        val seekCost: Long = 700,
    ) {
        var speed = 1f
        var loadingUntil = 0L
        var jumps = 0
        var speeds = mutableListOf<Float>()

        fun play(
            now: Long,
            ms: Long,
        ) {
            if (now >= loadingUntil) real += ms * speed
        }

        fun reading() = real.toLong() / step * step

        fun apply(
            move: GuestMove,
            now: Long,
        ) {
            when (move) {
                GuestMove.Stay -> Unit

                is GuestMove.Speed -> {
                    speed = move.value
                    speeds += move.value
                }

                is GuestMove.Jump -> {
                    real = move.position.toDouble()
                    speed = 1f
                    loadingUntil = now + seekCost
                    jumps++
                }
            }
        }
    }

    private fun follow(
        guest: Guest,
        room: PlayLine,
        seconds: Int,
        pace: GuestPace = GuestPace(),
        from: Long = 0,
    ): Double {
        var now = from
        repeat(seconds * 1000 / TICK) { i ->
            now += TICK
            guest.play(now, TICK.toLong())
            if (i % 4 == 0) guest.apply(pace.step(now, guest.reading(), room), now)
        }
        return room.positionAt(now) - guest.real
    }

    @Test
    fun aSmallGapIsMadeUpWithoutCuttingTheSound() {
        for (step in listOf(1L, 250L, 500L)) {
            for (off in listOf(-2000, -900, -500, 500, 900, 2000)) {
                val guest = Guest(60_000.0 - off, step)
                val left = follow(guest, PlayLine(60_000, 0, true), 90)
                assertEquals(0, guest.jumps, "step $step, off $off")
                assertTrue(abs(left) < 400, "step $step, off $off: left $left")
                assertEquals(1f, guest.speed)
            }
        }
    }

    @Test
    fun aGuestInStepIsLeftAlone() {
        for (step in listOf(1L, 250L, 500L)) {
            val guest = Guest(59_800.0, step)
            follow(guest, PlayLine(60_000, 0, true), 120)
            assertEquals(0, guest.jumps)
            assertTrue(guest.speeds.isEmpty(), "step $step: ${guest.speeds}")
        }
    }

    @Test
    fun aWideGapTakesOneJumpAndTheNextOneLandsCloser() {
        val pace = GuestPace()
        val guest = Guest(20_000.0, 250, seekCost = 1500)
        val left = follow(guest, PlayLine(60_000, 0, true), 60, pace)
        assertEquals(1, guest.jumps)
        assertTrue(abs(left) < 400, "left $left")
        pace.restart()
        guest.real = 10_000.0
        follow(guest, PlayLine(200_000, 60_000, true), 8, pace, from = 60_000)
        assertTrue(abs(PlayLine(200_000, 60_000, true).positionAt(68_000) - guest.real) < 400, "the cost of moving was learnt")
    }

    @Test
    fun aDeviceThatCannotKeepUpIsNotMovedOverAndOver() {
        val guest = Guest(0.0, 250, seekCost = 6000)
        follow(guest, PlayLine(60_000, 0, true), 60)
        assertTrue(guest.jumps <= 4, "${guest.jumps} jumps in a minute")
    }

    @Test
    fun aPausedRoomIsMatchedAtOnce() {
        assertEquals(GuestMove.Jump(30_000), GuestPace().step(1000, 5_000, PlayLine(30_000, 0, false)))
        assertEquals(GuestMove.Stay, GuestPace().step(1000, 29_800, PlayLine(30_000, 0, false)))
    }

    @Test
    fun theHostSaysNothingWhileTheLastSongsPositionLingers() {
        val pace = HostPace()
        pace.songChanged(10_000)
        val told = PlayLine(0, 10_000, true)
        assertTrue(!pace.believes(10_055, 221_442))
        assertTrue(pace.believes(10_055, 41))
        assertEquals(HostMove.Quiet, pace.step(10_055, 221_442, told))
        for (i in 1..40) assertEquals(HostMove.Quiet, pace.step(10_055 + i * 250L, i * 250L, told), "tick $i")
    }

    @Test
    fun aHostThatStartedLateSaysSoOnce() {
        val pace = HostPace()
        pace.songChanged(0)
        var told = PlayLine(0, 0, true)
        val moves = mutableListOf<HostMove>()
        for (i in 1..60) {
            val now = i * 250L
            val move = pace.step(now, (now - 1500).coerceAtLeast(0), told)
            if (move is HostMove.Drifted) told = PlayLine(move.position, now, true)
            if (move != HostMove.Quiet) moves += move
        }
        assertEquals(1, moves.size, moves.toString())
        assertIs<HostMove.Drifted>(moves.single())
    }

    @Test
    fun movingTheSongIsToldQuickly() {
        for (to in listOf(5_000L, 150_000L)) {
            val pace = HostPace()
            val told = PlayLine(60_000, 10_000, true)
            var now = 10_000L
            repeat(20) {
                now += 250
                assertEquals(HostMove.Quiet, pace.step(now, told.positionAt(now), told))
            }
            val movedAt = now
            var move: HostMove = HostMove.Quiet
            while (move == HostMove.Quiet && now < movedAt + 5_000) {
                now += 250
                move = pace.step(now, to + now - movedAt, told)
            }
            assertIs<HostMove.Moved>(move)
            assertTrue(now - movedAt <= 1_250, "took ${now - movedAt}")
            assertEquals(to + now - movedAt, move.position)
        }
    }

    @Test
    fun aHostStuckLoadingSpeaksOnlyWhenItGoesOn() {
        val pace = HostPace()
        val told = PlayLine(60_000, 10_000, true)
        var now = 10_000L
        val moves = mutableListOf<HostMove>()
        repeat(8) {
            now += 250
            pace.step(now, told.positionAt(now), told)
        }
        val stuck = told.positionAt(now)
        repeat(20) {
            now += 250
            pace.step(now, stuck, told).let { if (it != HostMove.Quiet) moves += it }
        }
        assertTrue(moves.isEmpty(), moves.toString())
    }

    private companion object {
        const val TICK = 100
    }
}
