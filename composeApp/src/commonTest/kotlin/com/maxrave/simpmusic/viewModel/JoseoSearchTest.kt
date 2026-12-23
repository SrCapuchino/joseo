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
package com.maxrave.simpmusic.viewModel

import com.maxrave.domain.data.model.searchResult.artists.ArtistsResult
import com.maxrave.domain.data.model.searchResult.songs.SongsResult
import kotlin.test.Test
import kotlin.test.assertEquals

// Added for Joseo.
class JoseoSearchTest {
    private fun item(
        kind: LibraryKind,
        title: String,
        subtitle: String = "",
    ) = LibraryItem(kind, title, title, subtitle, null)

    private val library =
        listOf(
            item(LibraryKind.SONG, "Mr. Moondial", "Quevedo"),
            item(LibraryKind.SONG, "NUEVAYoL", "Bad Bunny"),
            item(LibraryKind.SONG, "Corazón partío", "Alejandro Sanz"),
            item(LibraryKind.PLAYLIST, "Moon y otras"),
            item(LibraryKind.ARTIST, "Quevedo"),
        )

    private fun found(query: String) = libraryMatches(library, query).map { it.title }

    @Test
    fun accentsCaseAndPunctuationDoNotMatter() {
        assertEquals(listOf("Corazón partío"), found("CORAZON"))
        assertEquals(listOf("Mr. Moondial"), found("mr moondial"))
    }

    @Test
    fun titleAndArtistCanBeMixed() {
        assertEquals(listOf("Mr. Moondial"), found("moon quevedo"))
        assertEquals(listOf("Quevedo", "Mr. Moondial"), found("queve"))
    }

    @Test
    fun titlesThatStartWithItGoFirst() = assertEquals(listOf("Moon y otras", "Mr. Moondial"), found("moon"))

    @Test
    fun oneLetterOrTheMiddleOfAWordFindsNothing() {
        assertEquals(emptyList(), found("m"))
        assertEquals(emptyList(), found("dial"))
        assertEquals(emptyList(), found("  "))
    }

    private fun artist(name: String) = ArtistsResult(name, "UC$name", "", "", "", "", emptyList())

    private fun song(title: String) = SongsResult(null, null, null, null, null, null, null, null, null, title, title, null, "")

    @Test
    fun theBestResultIsTheArtistOnlyWhenTheirNameWasTyped() {
        val songs = listOf(song("Columbia"))
        val artists = listOf(artist("Quevedo"), artist("Columbia Mills"))
        assertEquals("Quevedo", (topResult("quevedo", songs, artists) as ArtistsResult).artist)
        assertEquals("Quevedo", (topResult("queve", songs, artists) as ArtistsResult).artist)
        assertEquals("Columbia", (topResult("columbia", songs, artists) as SongsResult).title)
        assertEquals("Quevedo", (topResult("columbia", emptyList(), artists) as ArtistsResult).artist)
        assertEquals(null, topResult("columbia", emptyList(), emptyList()))
    }
}
