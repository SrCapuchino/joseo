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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** How a track of a Spotify or Apple Music link file is matched to a YouTube Music search result. */
class LinkImportMatchTest {
    // Added for Joseo: real pairs that were missed, YouTube Music answering in Spanish.
    @Test
    fun `a guest credit written in another language still matches`() {
        val vogue = track("v1", "VOGUE (con Tame Impala y FKA Twigs)", 188, "Don Toliver")
        assertEquals(vogue, pickLinkImportMatch("VOGUE (feat. Tame Impala & FKA Twigs)", listOf("Don Toliver"), 187, listOf(vogue)))
        val winter = track("v2", "Winter Ahead", 235, "V")
        assertEquals(winter, pickLinkImportMatch("Winter Ahead (with PARK HYO SHIN)", listOf("V"), 234, listOf(winter)))
        // "Con" is also how a title may start.
        assertEquals("Con Altura", "Con Altura".withoutCredit())
        assertEquals("(Con Calma)", "(Con Calma)".withoutCredit())
    }

    @Test
    fun `a whole credit is split into its artists`() {
        assertEquals(listOf("KAROL G", "Judeline", "rusowsky"), linkImportArtists(listOf("KAROL G, Judeline & rusowsky")))
        assertEquals(listOf("Daft Punk", "Pharrell Williams"), linkImportArtists(listOf("Daft Punk", " Pharrell Williams ")))
        assertEquals(emptyList(), linkImportArtists(null))
    }

    @Test
    fun `a credit string matches a result that credits one of its artists`() {
        val result = track("v1", "Some Song", 200, "Judeline")
        val artists = linkImportArtists(listOf("KAROL G, Judeline & rusowsky"))
        assertEquals(result, pickLinkImportMatch("Some Song", artists, 200, listOf(result)))
    }

    @Test
    fun `a remix of the same length is not the original`() {
        val remix = track("remix", "Told You So (Brooks Remix)", 184, "Martin Garrix")
        val original = track("original", "Told You So", 187, "Martin Garrix")
        assertEquals(original, pickLinkImportMatch("Told You So", listOf("Martin Garrix"), 187, listOf(remix, original)))
    }

    @Test
    fun `a result more than three seconds off is rejected`() {
        val longer = track("v1", "Told You So", 191, "Martin Garrix")
        assertNull(pickLinkImportMatch("Told You So", listOf("Martin Garrix"), 187, listOf(longer)))
    }

    @Test
    fun `an unknown length leaves the decision to the title and artist`() {
        val result = track("v1", "One More Time", 320, "Daft Punk")
        assertEquals(result, pickLinkImportMatch("One More Time", listOf("Daft Punk"), 0, listOf(result)))
    }

    @Test
    fun `the same title by another artist is not a match`() {
        val cover = track("v1", "One More Time", 320, "Someone Else")
        assertNull(pickLinkImportMatch("One More Time", listOf("Daft Punk"), 320, listOf(cover)))
    }

    @Test
    fun `equal scores keep YouTube's order`() {
        val first = track("first", "One More Time", 320, "Daft Punk")
        val second = track("second", "One More Time", 321, "Daft Punk")
        assertEquals(first, pickLinkImportMatch("One More Time", listOf("Daft Punk"), 320, listOf(first, second)))
    }

    // Added for Joseo: what an import used to leave behind.
    private fun found(
        title: String,
        artist: String,
        seconds: Int,
        vararg results: Track,
    ) = findImportMatch(title, listOf(artist), seconds, results.toList())

    @Test
    fun `accents remaster notes and a few seconds do not hide a song`() {
        val partio = track("v1", "Corazon Partio", 346, "Alejandro Sanz")
        assertEquals(true, found("Corazón Partío", "Alejandro Sanz", 345, partio)?.sure)
        val faded = track("v2", "Faded", 212, "Alan Walker")
        assertEquals(true, found("Faded - Remastered 2011 Version", "Alan Walker", 212, faded)?.sure)
        assertEquals(true, found("Faded - Radio Edit", "Alan Walker", 205, faded)?.sure)
        val film = track("v3", "Shallow", 216, "Lady Gaga")
        assertEquals(true, found("Shallow - From \"A Star Is Born\" Soundtrack", "Lady Gaga", 215, film)?.sure)
    }

    @Test
    fun `an artist can be written otherwise or only in the title of an upload`() {
        assertEquals(true, found("Dynamite", "BTS", 199, track("v1", "Dynamite", 199, "방탄소년단"))?.sure)
        assertEquals(true, found("Un beso", "Rosalia", 180, track("v2", "ROSALÍA - Un Beso (Video Oficial)", 185, "Canal X"))?.sure)
    }

    @Test
    fun `another length is taken but marked`() = assertEquals(false, found("Song", "Artist", 200, track("v1", "Song", 240, "Artist"))?.sure)

    @Test
    fun `another song or another recording is still not taken`() {
        assertNull(found("One More Time", "Daft Punk", 320, track("v1", "One More Time", 300, "Someone Else")))
        assertNull(found("Yesterday", "Beatles", 125, track("v2", "Today", 125, "Beatles")))
        assertNull(found("Faded", "Alan Walker", 212, track("v3", "Faded (Remix)", 212, "Alan Walker")))
        assertNull(found("Faded", "Alan Walker", 212, track("v4", "Faded (En Vivo)", 212, "Alan Walker")))
        assertEquals("v5", found("Live Forever", "Oasis", 276, track("v5", "Live Forever (Remastered)", 277, "Oasis"))?.track?.videoId)
    }

    @Test
    fun `another recording is only a last resort and never karaoke`() {
        val live = track("v1", "Faded (Live)", 260, "Alan Walker")
        assertEquals(false, findOtherVersion("Faded", listOf("Alan Walker"), listOf(live))?.sure)
        assertNull(findOtherVersion("Faded", listOf("Alan Walker"), listOf(track("v2", "Faded (Karaoke)", 212, "Alan Walker"))))
        assertNull(findOtherVersion("Faded", listOf("Alan Walker"), listOf(track("v3", "Faded", 212, "Nobody"))))
    }

    @Test
    fun `the bare title drops what services add`() {
        assertEquals("Shallow", plainTitle("Shallow (feat. X) - From the film"))
        assertEquals("(Con Calma)", plainTitle("(Con Calma)"))
    }

    @Test
    fun `an earlier import is recognised and a short list of one's own is not`() {
        val source = songKeys((1..30).map { "Song number $it" })
        assertEquals(true, isEarlierImport(source, songKeys((1..22).map { "Song number $it (Remastered)" }), sameName = true))
        assertEquals(true, isEarlierImport(source, songKeys((1..25).map { "Song number $it" }), sameName = false))
        assertEquals(false, isEarlierImport(source, songKeys((1..6).map { "Song number $it" }), sameName = false))
        assertEquals(false, isEarlierImport(source, songKeys((1..20).map { "Other $it" }), sameName = true))
    }

    private fun track(
        videoId: String,
        title: String,
        seconds: Int,
        artist: String,
    ) = Track(
        album = null,
        artists = listOf(Artist(id = null, name = artist)),
        duration = "",
        durationSeconds = seconds,
        isAvailable = true,
        isExplicit = false,
        likeStatus = null,
        thumbnails = null,
        title = title,
        videoId = videoId,
        videoType = null,
        category = null,
        feedbackTokens = null,
        resultType = null,
    )
}
