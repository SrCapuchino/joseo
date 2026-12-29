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

package com.maxrave.media3.di

import androidx.media3.common.PlaybackException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CachedStreamTest {
    private fun link(
        itag: Int,
        length: Long?,
    ) = "https://r1.googlevideo.com/videoplayback?itag=$itag" + (length?.let { "&clen=$it" } ?: "") + "&range=0-99"

    @Test
    fun onlyTheSameFileContinuesACopy() {
        assertTrue(isSameFile(251, 5000, link(251, 5000)))
        assertFalse("another quality", isSameFile(774, 9000, link(251, 5000)))
        assertFalse("the same quality of another upload", isSameFile(251, 5000, link(251, 5100)))
    }

    @Test
    fun whatIsNotKnownDoesNotThrowACopyAway() {
        assertTrue(isSameFile(null, null, link(251, 5000)))
        assertTrue(isSameFile(251, null, link(251, 5000)))
        assertTrue(isSameFile(251, 5000, link(251, null)))
    }

    @Test
    fun aRefusedLinkSaysNothingAboutTheCopy() {
        assertTrue(saysUnreadable(PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED))
        assertFalse(saysUnreadable(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS))
        assertFalse(saysUnreadable(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED))
    }
}
