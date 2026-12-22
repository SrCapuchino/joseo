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

package com.maxrave.simpmusic.utils

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Added for Musiquita.
class CoverArtTest {
    @Test
    fun aVideoTitleNamesItsOwnArtist() {
        val queries = coverQueries(CoverQuery("Queen – Bohemian Rhapsody (Official Video Remastered)", listOf("Queen Official")))
        assertEquals(CoverQuery("Bohemian Rhapsody", listOf("Queen")), queries.first())
        assertEquals(CoverQuery("Queen – Bohemian Rhapsody", listOf("Queen Official")), queries.last())
    }

    @Test
    fun aPlainSongIsAskedForAsItIs() {
        assertEquals(
            listOf(CoverQuery("Columbia", listOf("Quevedo"))),
            coverQueries(CoverQuery("Columbia", listOf("Quevedo - Topic"))),
        )
        // The version stays: a live take has another cover.
        assertEquals("Creep (Live)", coverQueries(CoverQuery("Creep (Live)", listOf("Radiohead"))).single().title)
    }

    @Test
    fun nothingIsAskedWithoutAnArtist() {
        assertEquals(emptyList(), coverQueries(CoverQuery("Columbia", emptyList())))
    }

    @Test
    fun theCoverIsTheSameSongs() {
        val query = CoverQuery("Faded", listOf("Alan Walker"))
        val remix = DeezerTrack("Faded (Tiësto Remix)", "Alan Walker", "remix")
        val other = DeezerTrack("Faded", "ZHU", "other")
        val right = DeezerTrack("Faded", "Alan Walker", "right")
        assertEquals("right", pickCover(query, listOf(remix, other, right)))
        assertNull(pickCover(query, listOf(remix, other)))
    }

    @Test
    fun onlyVideoThumbnailsAreSwapped() {
        assertEquals("dQw4w9WgXcQ", videoIdOfThumbnail("https://i.ytimg.com/vi/dQw4w9WgXcQ/maxresdefault.jpg"))
        assertNull(videoIdOfThumbnail("https://lh3.googleusercontent.com/abc=w544-h544-l90-rj"))
    }

    @Test
    fun aCoverIsAskedForSharperOnlyWhenItIsTooSmall() {
        val url = "https://lh3.googleusercontent.com/abc=w226-h226-l90-rj"
        assertEquals("https://lh3.googleusercontent.com/abc=w1200-h1200-l90-rj", sharperCoverUrl(url, 900))
        assertNull(sharperCoverUrl(url, 200))
        assertNull(sharperCoverUrl("https://lh3.googleusercontent.com/abc=w1280-h720", 1400))
    }

    @Test
    fun deezerCoversComeInTheSizeDrawn() {
        val url = "https://cdn-images.dzcdn.net/images/cover/ab/1000x1000-000000-80-0-0.jpg"
        assertEquals("https://cdn-images.dzcdn.net/images/cover/ab/250x250-000000-80-0-0.jpg", deezerCoverAt(url, 150))
        assertEquals(url, deezerCoverAt(url, 1000))
    }
}
