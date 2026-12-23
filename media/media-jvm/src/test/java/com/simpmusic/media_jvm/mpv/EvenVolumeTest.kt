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
import org.junit.Assert.assertTrue
import org.junit.Test

class EvenVolumeTest {
    /** Figures YouTube gave for real songs. */
    @Test
    fun `most songs end up equally loud`() {
        listOf(-4.29f, -1.35f, -0.85f, 1.58f).forEach { assertEquals(-6.0, it + EvenVolume.gainOf(it), 1e-6) }
    }

    @Test
    fun `quiet songs are never raised`() = assertEquals(0.0, EvenVolume.gainOf(-18.95f), 0.0)

    @Test
    fun `a song nothing is known about does not stand out`() {
        listOf(null, Float.NaN, 500f).forEach { assertTrue(EvenVolume.gainOf(it) in -8.0..-3.0) }
    }
}
