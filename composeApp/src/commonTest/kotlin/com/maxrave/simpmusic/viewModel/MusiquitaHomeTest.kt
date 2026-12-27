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

import com.maxrave.domain.data.entities.SongEntity
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

// Added for Musiquita.
class MusiquitaHomeTest {
    private val today = LocalDate(2026, 12, 22)

    private fun song(
        id: String,
        lastPlayed: LocalDateTime,
        liked: LocalDateTime? = null,
    ) = SongEntity(
        videoId = id,
        duration = "3:00",
        durationSeconds = 180,
        isAvailable = true,
        isExplicit = false,
        likeStatus = "",
        title = id,
        videoType = "",
        category = null,
        resultType = null,
        liked = true,
        favoriteAt = liked,
        inLibrary = lastPlayed,
    )

    @Test
    fun theOrderSurvivesBeingStored() {
        val changed =
            parseHomeSections(null).reversed().map { if (it.section == HomeSection.ALBUMS) it.copy(visible = false) else it }
        assertEquals(changed, parseHomeSections(changed.toStored()))
    }

    @Test
    fun aShelfTheStoredTextLacksGoesInItsPlaceAndShows() {
        val sections = parseHomeSections("artists:0,unknown:1,recent:1")
        assertEquals(HomeSection.entries.toSet(), sections.map { it.section }.toSet())
        assertEquals(HomeSection.entries.size, sections.size)
        assertEquals(listOf(HomeSection.FLOW, HomeSection.INSPIRED, HomeSection.DAILY, HomeSection.ARTISTS), sections.take(4).map { it.section })
        assertEquals(listOf(HomeSection.ARTISTS), sections.filterNot { it.visible }.map { it.section })
    }

    @Test
    fun onlyFavouritesNotHeardLatelyAreForgotten() {
        val old = LocalDateTime(2026, 10, 1, 12, 0)
        val lately = LocalDateTime(2026, 12, 20, 12, 0)
        val liked = listOf(song("old", old), song("heard", lately), song("history", old), song("just liked", old, liked = lately))
        assertEquals(listOf("old"), forgottenFavorites(liked, setOf("history"), today).map { it.videoId })
    }

    @Test
    fun forgottenFavouritesKeepTheirOrderAllDay() {
        val liked = (1..40).map { song("s$it", LocalDateTime(2026, 9, 1, 12, 0)) }
        assertEquals(forgottenFavorites(liked, emptySet(), today), forgottenFavorites(liked.reversed(), emptySet(), today))
    }

    @Test
    fun artistsTakeTurns() {
        assertEquals(listOf(1, 4, 5, 2, 6, 3), interleave(listOf(listOf(1, 2, 3), listOf(4), listOf(5, 6))))
        assertEquals(emptyList(), interleave<Int>(emptyList()))
    }
}
