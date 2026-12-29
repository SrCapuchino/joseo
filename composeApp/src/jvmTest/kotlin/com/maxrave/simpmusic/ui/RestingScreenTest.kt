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

package com.maxrave.simpmusic.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.maxrave.simpmusic.extension.titleMarquee
import com.maxrave.simpmusic.ui.component.AudioPlayingIndicator
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What keeps the screen drawing when nobody touches it costs battery on a phone and a core on a PC. */
class RestingScreenTest {
    private fun scene(content: @Composable () -> Unit) = ImageComposeScene(400, 100) { content() }

    @Test
    fun aLongTitleComesToRest() {
        val scene =
            scene {
                Column(Modifier.width(120.dp)) {
                    BasicText("A title much longer than the row it is written in", Modifier.titleMarquee(iterations = Int.MAX_VALUE))
                }
            }
        try {
            // Its own clock, ten pictures a second: two minutes take a moment.
            var now = 0L
            var moved = false
            repeat(1_200) {
                scene.render(now).close()
                moved = moved || scene.hasInvalidations()
                now += 100_000_000L
            }
            assertTrue(moved, "it has to go by at least once")
            repeat(3) {
                scene.render(now).close()
                now += 100_000_000L
            }
            assertFalse(scene.hasInvalidations(), "still moving after two minutes")
        } finally {
            scene.close()
        }
    }

    @Test
    fun thePlayingBarsDoNotTakeEveryFrame() {
        val scene = scene { AudioPlayingIndicator(Modifier.size(40.dp)) }
        try {
            var drawn = 0
            val start = System.nanoTime()
            while (System.nanoTime() - start < 1_500_000_000L) {
                if (scene.hasInvalidations()) {
                    scene.render(System.nanoTime() - start).close()
                    drawn++
                }
                Thread.sleep(4)
            }
            println("OUT bars drawn $drawn times in 1.5 s")
            assertTrue(drawn in 10..90, "drawn $drawn times")
        } finally {
            scene.close()
        }
    }
}
