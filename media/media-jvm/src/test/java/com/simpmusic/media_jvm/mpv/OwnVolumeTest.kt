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

package com.simpmusic.media_jvm.mpv

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.pow

class OwnVolumeTest {
    /** mpv cubes what it is given. */
    private fun heard(
        master: Int,
        sleep: Int,
        fade: Int,
    ) = (OwnVolume.percent(master, sleep, fade) / 100).pow(3)

    @Test
    fun `full is full and zero is silent`() {
        assertEquals(1.0, heard(100, 100, 100), 1e-9)
        assertEquals(0.0, heard(0, 100, 100), 1e-9)
        assertEquals(0.0, heard(100, 0, 100), 1e-9)
    }

    @Test
    fun `the sleep timer fades as it did, whatever the volume`() {
        assertEquals(0.3, heard(100, 30, 100), 1e-9)
        assertEquals(0.3 * heard(40, 100, 100), heard(40, 30, 100), 1e-9)
    }

    @Test
    fun `a crossfade multiplies as it did`() = assertEquals(0.5.pow(3) * heard(40, 100, 100), heard(40, 100, 50), 1e-9)
}
