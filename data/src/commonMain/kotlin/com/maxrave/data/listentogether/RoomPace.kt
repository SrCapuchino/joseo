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

// Added for Joseo.

/** A song's playhead as last told: at [position] when the clock said [at]. */
internal data class PlayLine(
    val position: Long,
    val at: Long,
    val playing: Boolean,
) {
    fun positionAt(now: Long): Long = if (playing) position + (now - at) else position
}

/**
 * How far one playhead is behind another, out of its latest readings. mpv renews its position two to four
 * times a second, so most readings are a little old and only ever too low: the smallest gap is the true one.
 */
private class Gap(
    private val size: Int,
) {
    private val samples = ArrayDeque<Long>()
    private var lastReading: Long? = null
    private var stillSince = 0L

    val full get() = samples.size >= size

    fun clear() {
        samples.clear()
        lastReading = null
    }

    /** The gap once there are enough readings; null meanwhile, and while the player stands still loading. */
    fun add(
        now: Long,
        reading: Long,
        expected: Long,
    ): Long? {
        val before = lastReading
        lastReading = reading
        if (before == null || reading != before) stillSince = now
        if (before == null || now - stillSince >= STILL_MS) {
            samples.clear()
            return null
        }
        val gap = expected - reading
        if (samples.isNotEmpty() && abs(samples.last() - gap) > LEAP_MS) samples.clear()
        samples.addLast(gap)
        while (samples.size > size) samples.removeFirst()
        return samples.min().takeIf { full }
    }

    private companion object {
        const val STILL_MS = 1_000L

        /** Two readings further apart than this are not the same stretch of playing: somebody moved the song. */
        const val LEAP_MS = 1_500L
    }
}

internal sealed interface GuestMove {
    data object Stay : GuestMove

    data class Speed(
        val value: Float,
    ) : GuestMove

    data class Jump(
        val position: Long,
    ) : GuestMove
}

/**
 * Keeps a guest's song next to the room's without anyone hearing it. Moving the song cuts the sound, so it
 * is kept for real gaps; a small one is made up by playing a touch faster or slower.
 */
internal class GuestPace {
    private val gap = Gap(SAMPLES)

    /** The speed the guest should be playing at now. */
    var speed = 1f
        private set
    private var lastJumpAt: Long? = null
    private var measuringJump = false

    /** What a jump takes on this device before sound comes back. Learnt from each one. */
    private var jumpCost = 300L

    /** Another song, or somebody moved this one: what was measured no longer holds. */
    fun restart() {
        gap.clear()
        speed = 1f
        lastJumpAt = null
        measuringJump = false
    }

    fun step(
        now: Long,
        reading: Long,
        room: PlayLine,
    ): GuestMove {
        val expected = room.positionAt(now)
        if (!room.playing) {
            gap.clear()
            // Nothing sounds, so nothing is cut.
            val waited = lastJumpAt?.let { now - it >= PAUSED_JUMP_EVERY_MS } ?: true
            if (abs(expected - reading) > PAUSED_GAP_MS && waited) {
                lastJumpAt = now
                return GuestMove.Jump(expected)
            }
            return changeSpeed(1f)
        }
        val behind = gap.add(now, reading, expected) ?: return GuestMove.Stay
        if (measuringJump) {
            measuringJump = false
            jumpCost = (jumpCost + behind).coerceIn(0L, MAX_JUMP_COST_MS)
        }
        if (abs(behind) > JUMP_GAP_MS) {
            val waited = lastJumpAt?.let { now - it >= JUMP_EVERY_MS } ?: true
            if (waited) {
                lastJumpAt = now
                measuringJump = true
                speed = 1f
                gap.clear()
                return GuestMove.Jump((expected + jumpCost).coerceAtLeast(0L))
            }
        }
        return changeSpeed(
            when {
                abs(behind) >= START_GAP_MS || (speed != 1f && abs(behind) > STOP_GAP_MS && (behind > 0) == (speed > 1f)) -> {
                    val by = if (abs(behind) > WIDE_GAP_MS) WIDE_STEP else STEP
                    if (behind > 0) 1f + by else 1f - by
                }

                else -> 1f
            },
        )
    }

    private fun changeSpeed(wanted: Float): GuestMove {
        if (wanted == speed) return GuestMove.Stay
        speed = wanted
        return GuestMove.Speed(wanted)
    }

    private companion object {
        const val SAMPLES = 5
        const val START_GAP_MS = 350L
        const val STOP_GAP_MS = 80L
        const val WIDE_GAP_MS = 1_000L
        const val STEP = 0.02f
        const val WIDE_STEP = 0.04f
        const val JUMP_GAP_MS = 2_500L
        const val JUMP_EVERY_MS = 10_000L
        const val PAUSED_GAP_MS = 750L
        const val PAUSED_JUMP_EVERY_MS = 1_000L
        const val MAX_JUMP_COST_MS = 8_000L
    }
}

internal sealed interface HostMove {
    data object Quiet : HostMove

    /** The host moved the song: everyone moves. */
    data class Moved(
        val position: Long,
    ) : HostMove

    /** The host runs a little apart from what it told the room, by loading or by a hiccup. */
    data class Drifted(
        val position: Long,
    ) : HostMove
}

/** Tells the room when the host is no longer where it said, and only then. */
internal class HostPace {
    private val gap = Gap(SAMPLES)
    private var songAt = 0L
    private var lastToldAt = 0L
    private var pausedOff = 0

    fun songChanged(now: Long) {
        songAt = now
        gap.clear()
    }

    /** False while the player still answers with where the last song was, which it does for a moment. */
    fun believes(
        now: Long,
        reading: Long,
    ): Boolean = now - songAt >= SETTLE_MS || reading <= now - songAt + SETTLE_SLACK_MS

    fun step(
        now: Long,
        reading: Long,
        told: PlayLine,
    ): HostMove {
        if (!believes(now, reading)) {
            gap.clear()
            return HostMove.Quiet
        }
        val expected = told.positionAt(now)
        if (!told.playing) {
            gap.clear()
            pausedOff = if (abs(expected - reading) > PAUSED_GAP_MS) pausedOff + 1 else 0
            if (pausedOff < 2) return HostMove.Quiet
            pausedOff = 0
            return HostMove.Moved(reading)
        }
        pausedOff = 0
        val behind = gap.add(now, reading, expected) ?: return HostMove.Quiet
        val real = (expected - behind).coerceAtLeast(0L)
        return when {
            abs(behind) > MOVED_GAP_MS -> HostMove.Moved(real).also { told(now) }
            abs(behind) > DRIFT_GAP_MS && now - lastToldAt >= TELL_EVERY_MS -> HostMove.Drifted(real).also { told(now) }
            else -> HostMove.Quiet
        }
    }

    private fun told(now: Long) {
        lastToldAt = now
        gap.clear()
    }

    private companion object {
        const val SAMPLES = 4
        const val SETTLE_MS = 4_000L
        const val SETTLE_SLACK_MS = 2_000L
        const val MOVED_GAP_MS = 2_500L
        const val DRIFT_GAP_MS = 400L
        const val TELL_EVERY_MS = 4_000L
        const val PAUSED_GAP_MS = 750L
    }
}
