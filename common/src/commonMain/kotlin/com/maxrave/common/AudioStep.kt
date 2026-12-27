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
package com.maxrave.common

/** How good each of YouTube's sound streams is, whatever its format. */
object AudioStep {
    /** The ones the quality settings can end up with, best first. */
    val CHOICES: List<Int> = listOf(ITAG.AUDIO_OPUS_HIGH, ITAG.AUDIO_AAC_HIGH, ITAG.AUDIO_OPUS_MEDIUM, 140, ITAG.AUDIO_OPUS_LOW)

    /** Every sound-only stream YouTube serves, the ones never chosen included. */
    val ITAGS: Set<Int> = CHOICES.toSet() + setOf(139, 249, 256, 258, 325, 328, 599, 600)

    /** 3 for 256 kbps, 2 for about 128, 1 for less, 0 for what is not a known sound stream. */
    fun of(itag: Int?): Int =
        when (itag) {
            ITAG.AUDIO_OPUS_HIGH, ITAG.AUDIO_AAC_HIGH -> 3
            ITAG.AUDIO_OPUS_MEDIUM, 140 -> 2
            ITAG.AUDIO_OPUS_LOW, 139, 249, 599, 600 -> 1
            else -> 0
        }

    /**
     * What to play when a song does not come in the quality asked for, nearest first. "High" is served to
     * Premium accounts only: without one it used to find no sound at all.
     */
    fun nearest(wanted: Int): List<Int> =
        CHOICES.sortedWith(
            compareBy(
                { it != wanted },
                // The same step in the other format, then the steps under it, then the ones above.
                { if (of(it) <= of(wanted)) of(wanted) - of(it) else 10 + of(it) - of(wanted) },
            ),
        )
}
