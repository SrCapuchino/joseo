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

package com.maxrave.data.repository

import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.domain.data.model.searchResult.songs.Artist
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.TestTimeSource

class StandInsTest {
    private val alice = WantedSong("Alice's Theme", listOf("Danny Elfman"), "Alice In Wonderland", 308)

    private fun track(
        id: String,
        title: String,
        artist: String,
        seconds: Int,
    ) = Track(null, listOf(Artist(null, artist)), "", seconds, true, false, "", null, title, id, "", null, null, null, "")

    private val video = track("video", "Alice in Wonderland (Score) 2010- Alice's Theme", "SomeUploader", 307)
    private val song = track("song", "Alice's Theme", "Danny Elfman", 308)

    @Test
    fun aVideoOfTheSameRecordingStandsIn() {
        assertEquals(listOf("video"), standInsFor("own", alice, listOf(video), videos = true).map { it.videoId })
        assertEquals(listOf("song"), standInsFor("own", alice, listOf(song), videos = false).map { it.videoId })
    }

    @Test
    fun anythingThatMayBeAnotherRecordingDoesNot() {
        val wrong =
            listOf(
                track("own", "Alice's Theme", "Danny Elfman", 308),
                track("cover", "Alice's Theme - Alice in Wonderland (cover)", "SomeUploader", 308),
                track("piano", "Alice in Wonderland - Alice's Theme Piano", "SomeUploader", 308),
                track("long", "Danny Elfman - Alice's Theme", "SomeUploader", 340),
                track("other", "Alice in Wonderland - Little Alice", "SomeUploader", 308),
                track("nameless", "Alice's Theme", "SomeUploader", 308),
                track("live", "Danny Elfman - Alice's Theme (Live)", "SomeUploader", 308),
                track("unknown", "Danny Elfman - Alice's Theme", "SomeUploader", 0),
            )
        assertEquals(emptyList(), standInsFor("own", alice, wrong, videos = true).map { it.videoId })
        assertEquals(emptyList(), standInsFor("own", WantedSong("Alice's Theme", listOf("Danny Elfman"), null, 0), listOf(song), videos = false))
    }

    private val searched = mutableListOf<Boolean>()
    private val played = mutableListOf<String>()
    private var plays = setOf("video")
    private val clock = TestTimeSource()
    private var online = true
    private val standIns =
        StandIns(
            search = { _, videos ->
                searched += videos
                if (!online) error("no network")
                if (videos) listOf(video) else listOf(song)
            },
            play = {
                played += it
                if (it in plays) Result.success("sound of $it") else Result.failure(RuntimeException())
            },
            clock = clock,
        )

    @Test
    fun theOneFoundIsKeptForTheNextTime() =
        runBlocking {
            assertEquals("video" to "sound of video", standIns.forSong("own", alice))
            assertEquals(listOf("song", "video"), played)
            assertEquals("video" to "sound of video", standIns.forSong("own", alice))
            assertEquals(2, searched.size, "the second time nothing is searched")
        }

    @Test
    fun aSongWithoutOneIsNotSearchedAgainForAWhile() =
        runBlocking {
            plays = emptySet()
            assertNull(standIns.forSong("own", alice))
            assertNull(standIns.forSong("own", alice))
            assertEquals(2, searched.size)
            clock += 7.hours
            plays = setOf("song")
            assertEquals("song" to "sound of song", standIns.forSong("own", alice))
        }

    @Test
    fun withoutNetworkNothingIsConcluded() =
        runBlocking {
            online = false
            assertNull(standIns.forSong("own", alice))
            online = true
            assertEquals("video" to "sound of video", standIns.forSong("own", alice))
        }
}
