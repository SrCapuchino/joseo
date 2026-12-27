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

import com.maxrave.domain.data.entities.NewFormatEntity
import com.maxrave.domain.extension.now
import com.maxrave.domain.manager.DataStoreManager
import com.maxrave.domain.repository.StreamRepository
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

/** When a song kept in low may be thrown away for a better one, and above all when it may not. */
class CachedQualityTest {
    private val dropped = mutableListOf<String>()
    private var whole = true
    private var itag: Int? = 250
    private var download = false
    private var cached = true
    private var canBeBetter = true
    private var fits = true
    private var refused = false
    private var link: Int? = 251
    private var expires = LocalDateTime(2999, 1, 1, 0, 0)
    private var time = 0L

    private val bytes =
        object : CachedBytes {
            override fun any(mediaId: String) = cached

            override fun whole(mediaId: String) = whole

            override fun itag(mediaId: String) = itag

            override fun isDownload(mediaId: String) = download

            override fun drop(mediaId: String) {
                dropped += mediaId
            }
        }

    private inline fun <reified T> fake(crossinline answer: (String) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ -> answer(method.name) } as T

    private val quality =
        CachedQuality(
            bytes,
            fake<DataStoreManager> { null },
            fake<StreamRepository> { name ->
                when (name) {
                    "canSoundBetter" -> canBeBetter
                    "storedFormatFitsNetwork" -> fits
                    "is403Url" -> flowOf(refused)
                    "getNewFormat" -> flowOf(link?.let(::row))
                    else -> error("$name must not be called")
                }
            },
            clock = { time },
        )

    private fun row(itag: Int) =
        NewFormatEntity(
            videoId = "a", itag = itag, mimeType = null, codecs = null, bitrate = null, sampleRate = null, contentLength = null,
            loudnessDb = null, lengthSeconds = null, playbackTrackingVideostatsPlaybackUrl = null, playbackTrackingAtrUrl = null,
            playbackTrackingVideostatsWatchtimeUrl = null, expiredTime = expires, cpn = null,
            audioUrl = "https://r1.googlevideo.com/videoplayback?itag=$itag",
        )

    private fun start(position: Long = 0L) = runBlocking { quality.beforeReading("a", position) }

    @Test
    fun aBetterLinkAtHandReplacesTheOldCopy() {
        assertFalse(start())
        assertEquals(listOf("a"), dropped)
    }

    @Test
    fun withoutTheLinkItPlaysAsItIsAndTheLinkIsLookedUp() {
        link = null
        assertTrue(start())
        link = 250
        fits = false
        time += HOUR
        assertTrue(start())
        assertTrue(dropped.isEmpty())
    }

    @Test
    fun aDeadLinkKeepsTheCopy() {
        refused = true
        assertTrue(start())
        refused = false
        expires = now().let { LocalDateTime(2000, 1, 1, 0, 0) }
        time += HOUR
        assertTrue(start())
        assertTrue(dropped.isEmpty())
    }

    @Test
    fun nothingIsDroppedWhileTheSongPlays() {
        link = null
        assertTrue(start())
        // Its link arrives, and the waveform reads the song again from the start.
        link = 251
        time += HOUR / 10
        assertFalse(start())
        assertFalse(start(position = 5L * 1024 * 1024))
        assertTrue(dropped.isEmpty())
        time += HOUR
        start()
        assertEquals(listOf("a"), dropped)
    }

    @Test
    fun aSongThatComesNoBetterIsLeftAlone() {
        link = 250
        assertFalse(start())
        assertTrue(dropped.isEmpty())
    }

    @Test
    fun mobileDataAndDownloadsAreLeftAlone() {
        canBeBetter = false
        assertFalse(start())
        canBeBetter = true
        download = true
        time += HOUR
        assertFalse(start())
        assertTrue(dropped.isEmpty())
    }

    @Test
    fun halfASongStartsAgainInTheRightQuality() {
        whole = false
        link = null
        assertFalse(start())
        assertEquals(listOf("a"), dropped)
    }

    private companion object {
        const val HOUR = 60L * 60 * 1_000_000_000 + 1
    }
}
