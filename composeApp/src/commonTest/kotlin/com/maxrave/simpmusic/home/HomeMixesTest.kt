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


package com.maxrave.simpmusic.home

import com.maxrave.domain.data.entities.SongEntity
import com.maxrave.domain.data.model.genre.SongGenre
import kotlinx.datetime.LocalDate
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

// Added for Joseo.
class HomeMixesTest {
    private val today = LocalDate(2026, 12, 27)
    private val tomorrow = LocalDate(2026, 12, 28)

    private fun song(
        id: String,
        artist: String,
        title: String = id,
        genres: List<String>? = null,
    ) = SongEntity(
        videoId = id,
        duration = "3:00",
        durationSeconds = 180,
        isAvailable = true,
        isExplicit = false,
        likeStatus = "",
        title = title,
        videoType = "",
        category = null,
        resultType = null,
        artistName = listOf(artist),
        artistId = listOf("UC$artist"),
        genres = genres?.map { SongGenre("G$it", it) },
    )

    @Test
    fun karaokeAndTributesAreLeftOut() {
        val songs =
            listOf(
                song("1", "Party Tyme Karaoke", "Style (Made Popular By Taylor Swift) [Vocal Version]"),
                song("2", "Cover Love", "La Bamba (Originally Performed By Los Lobos)"),
                song("3", "Weather Girls Tribute Band", "It's Raining Men"),
                song("4", "Guitarricadelafuente", "La Nieve"),
                song("5", "BoyViolin", "Monster Violin Cover"),
            )
        assertEquals(listOf("4", "5"), songs.filterNot { it.isStandIn() }.map { it.videoId })
        assertEquals(setOf("4", "5"), inspiringSongs(songs, emptyList(), songs, today).map { it.videoId }.toSet())
    }

    @Test
    fun mixesStartWithTheLastSongsAndNeverRepeatAnArtist() {
        val recent = (1..10).map { song("r$it", "A${it / 2}") }
        val liked = (1..60).map { song("l$it", "B${it % 30}") }
        val picked = inspiringSongs(recent, emptyList(), liked, today)
        assertEquals(12, picked.size)
        assertEquals(listOf("r1", "r2", "r4", "r6"), picked.take(4).map { it.videoId })
        assertEquals(12, picked.map { it.artistName }.distinct().size)
    }

    @Test
    fun theDaysMixesLastTheDayAndChangeTheNext() {
        val taste = (1..200).map { song("s$it", "A${it % 25}", genres = if (it <= 40) listOf(if (it % 2 == 0) "Rock" else "Pop") else null) }
        val mixes = dailyMixes(taste, today)
        assertEquals(mixes, dailyMixes(taste, today))
        assertNotEquals(mixes.map { it.id }, dailyMixes(taste, tomorrow).map { it.id })
        assertEquals(8, mixes.size)
        assertEquals(mixes.size, mixes.map { it.id }.distinct().size)
        assertEquals(setOf("Rock", "Pop"), mixes.filter { it.channelId == null }.map { it.title }.toSet())
    }

    @Test
    fun aStyleNeedsSeveralArtistsAndIsNotOfferedTwice() {
        val one = (1..10).map { song("a$it", "Eve", genres = listOf("J-Pop")) }
        assertFalse(dailyMixes(one, today).any { it.channelId == null })
        val twins = (1..20).map { song("t$it", "A${it % 5}", genres = listOf("Rock", "Rock en español")) }
        assertEquals(1, dailyMixes(twins, today).count { it.channelId == null })
    }

    @Test
    fun seedsAreOfDifferentArtistsWhenThereAre() {
        val taste = (1..30).map { song("s$it", if (it <= 26) "Same" else "Other$it") }
        repeat(20) {
            val seeds = taste.seeds(Random(it))
            assertEquals(3, seeds.distinct().size)
            assertTrue(seeds.count { id -> id.drop(1).toInt() <= 26 } <= 1)
        }
        assertEquals(listOf("only"), listOf(song("only", "A")).seeds())
        assertEquals(emptyList(), emptyList<SongEntity>().seeds())
    }
}
