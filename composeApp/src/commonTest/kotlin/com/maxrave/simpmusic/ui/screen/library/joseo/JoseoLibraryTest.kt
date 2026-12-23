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

package com.maxrave.simpmusic.ui.screen.library.joseo

import com.maxrave.simpmusic.viewModel.LibrarySidebarItem
import com.maxrave.simpmusic.viewModel.LibrarySidebarKind
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

// Added for Joseo.
class JoseoLibraryTest {
    private fun item(
        title: String,
        kind: LibrarySidebarKind,
        day: Int,
        subtitle: String? = null,
    ) = LibrarySidebarItem(title, kind, title, subtitle, null, LocalDateTime(2026, 12, day, 10, 0), title, null)

    private val items =
        listOf(
            item("Verano", LibrarySidebarKind.PLAYLIST, 3),
            item("Élite", LibrarySidebarKind.ALBUM, 9, "Quevedo"),
            item("Quevedo", LibrarySidebarKind.ARTIST, 5),
            item("Antiguas", LibrarySidebarKind.PLAYLIST, 7),
        )
    private val saved = listOf(item("Verano", LibrarySidebarKind.PLAYLIST, 3))

    private fun titles(
        filter: LibraryFilter = LibraryFilter.ALL,
        byName: Boolean = false,
        query: String = "",
    ) = libraryList(items, saved, filter, byName, query).map { it.title }

    @Test
    fun newestFirstOrByNameWithoutMindingAccents() {
        assertEquals(listOf("Élite", "Antiguas", "Quevedo", "Verano"), titles())
        assertEquals(listOf("Antiguas", "Élite", "Quevedo", "Verano"), titles(byName = true))
    }

    @Test
    fun aChipKeepsItsKind() {
        assertEquals(listOf("Antiguas", "Verano"), titles(LibraryFilter.PLAYLISTS))
        assertEquals(listOf("Verano"), titles(LibraryFilter.DOWNLOADED))
    }

    @Test
    fun searchReadsTitleAndArtist() {
        assertEquals(listOf("Élite", "Quevedo"), titles(query = "queve"))
        assertEquals(listOf("Élite"), titles(query = "elite quevedo"))
        assertEquals(emptyList(), titles(query = "nada"))
    }

    @Test
    fun aKindWithNothingGetsNoChipUnlessChosen() {
        val plain = shownFilters(items, emptyList(), LibraryFilter.ALL)
        assertEquals(
            listOf(LibraryFilter.ALL, LibraryFilter.PLAYLISTS, LibraryFilter.ALBUMS, LibraryFilter.ARTISTS, LibraryFilter.RECENT),
            plain,
        )
        assertEquals(true, LibraryFilter.PODCASTS in shownFilters(items, emptyList(), LibraryFilter.PODCASTS))
    }
}
