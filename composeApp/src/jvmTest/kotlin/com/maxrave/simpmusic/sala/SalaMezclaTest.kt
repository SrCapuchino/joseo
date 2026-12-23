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
package com.maxrave.simpmusic.sala

import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.domain.data.model.searchResult.songs.Artist
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Added for Joseo.
class SalaMezclaTest {
    private val mezcla = SalaMezcla(Random(7))

    @Test
    fun everybodyGetsTheirShare() {
        val picked = mezcla.pick(12, mapOf("Ana" to songs("ana", 20), "Leo" to songs("leo", 20)), songs("new", 20), emptySet())
        assertEquals(12, picked.size)
        assertEquals(listOf(4, 4, 4), listOf("ana", "leo", "new").map { who -> picked.count { it.videoId.startsWith(who) } })
        assertEquals(12, picked.map { it.videoId }.toSet().size)
    }

    @Test
    fun nothingHeardComesBack() {
        val taste = songs("ana", 6)
        val heard = taste.take(4).map { it.videoId }.toSet()
        assertEquals(taste.drop(4).map { it.videoId }.toSet(), mezcla.pick(12, mapOf("Ana" to taste), emptyList(), heard).map { it.videoId }.toSet())
    }

    @Test
    fun anArtistDoesNotComeTwiceInARowUnlessThereIsNobodyElse() {
        val taste = List(6) { song("a$it", "Same") } + List(6) { song("b$it", "Other $it") }
        val picked = mezcla.pick(10, mapOf("Ana" to taste), emptyList(), emptySet(), lastArtist = "same")
        assertTrue(picked.first().mainArtist() != "same")
        val onlyOne = mezcla.pick(3, mapOf("Ana" to List(3) { song("a$it", "Same") }), emptyList(), emptySet())
        assertEquals(3, onlyOne.size)
    }

    @Test
    fun aMoodPlaysOnlyWhatItsRadioBrings() {
        val picked = mezcla.pick(5, emptyMap(), songs("new", 20), emptySet())
        assertTrue(picked.all { it.videoId.startsWith("new") } && picked.size == 5)
    }

    @Test
    fun theAgreementTravelsAsText() {
        val ajustes = SalaAjustes(SalaMood.HAPPY, setOf(SalaStyle.HOUSE, SalaStyle.TECHNO))
        assertEquals("joseo|alegre|house,techno", ajustes.encode())
        assertEquals(ajustes, SalaAjustes.decode(ajustes.encode()))
        assertEquals(SalaAjustes(), SalaAjustes.decode(SalaAjustes().encode()))
        assertEquals(SalaAjustes(null, setOf(SalaStyle.HOUSE)), SalaAjustes.decode("joseo|nueva|house,futura"))
        assertNull(SalaAjustes.decode("Mis favoritas"))
    }

    // Titles as YouTube Music gave them on 2026-12-23.
    @Test
    fun onlyPlaylistsOfTheStyleAreUsed() {
        fun fitting(
            style: SalaStyle,
            mood: SalaMood?,
            vararg titles: String,
        ) = playlistsFor(style, mood, titles.toList()).map { titles[it] }
        assertEquals(listOf("Melodic House & Techno 2026", "Techno Trip"), fitting(SalaStyle.TECHNO, null, "Tomorrowland 2024 Lineup", "Melodic House & Techno 2026", "Turkish Club Hits", "Techno Trip"))
        assertEquals(listOf("Pop de Oro"), fitting(SalaStyle.POP, null, "100% Turkish Pop", "Indonesian Pop Hits 2026", "Pop de Oro"))
        assertEquals(listOf("Reggae alegre"), fitting(SalaStyle.REGGAE, SalaMood.HAPPY, "Reggae Esencial", "Hot Reggaeton", "Natty & Nice: reggae para Navidad", "Reggae alegre"))
        assertEquals(listOf("Bachata Romántica"), fitting(SalaStyle.BACHATA, SalaMood.RELAX, "Bachata Mix", "Bachata Romántica"))
        assertEquals(listOf("Metal Moshpit"), fitting(SalaStyle.METAL, SalaMood.RELAX, "Metal Moshpit", "Queens of J-Metal"))
        assertEquals(listOf("Reggaetón de la Vieja Guardia"), fitting(SalaStyle.REGGAETON, null, "Reggaetón de la Vieja Guardia", "Merengue Mix"))
        assertEquals(emptyList(), fitting(SalaStyle.FLAMENCO, null, "Presenting Miles Davis"))
    }

    @Test
    fun aPastedInvitationGivesItsCode() {
        assertEquals("ABCD1234", invitedCode("Entra en mi sala de Joseo. Código: ABCD1234"))
        assertEquals("ABCD1234", invitedCode("simpmusic://listen-together?code=ABCD1234"))
        assertNull(invitedCode("ABCD12"))
        assertNull(invitedCode("Entra en mi sala"))
    }
}

internal fun songs(
    who: String,
    count: Int,
) = List(count) { song("$who$it", "$who artist $it") }

internal fun song(
    id: String,
    artist: String,
) = Track(null, listOf(Artist(null, artist)), null, 180, true, false, null, null, "Song $id", id, null, null, null, null)
