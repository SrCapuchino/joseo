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

// Added for Joseo

package com.maxrave.simpmusic.playlistimport

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaylistImportTest {
    @Test
    fun findsTheListInWhatPeoplePaste() {
        val id = "37i9dQZF1DXcBWIGoYBM5M"
        assertEquals(PlaylistLink.Spotify(false, id), PlaylistLink.find("https://open.spotify.com/playlist/$id?si=abc"))
        assertEquals(PlaylistLink.Spotify(false, id), PlaylistLink.find("Mira esto https://open.spotify.com/intl-es/playlist/$id"))
        assertEquals(PlaylistLink.Spotify(true, id), PlaylistLink.find("spotify:album:$id"))
        assertEquals(PlaylistLink.Deezer(false, "3155776842"), PlaylistLink.find("https://www.deezer.com/es/playlist/3155776842?utm=1"))
        assertEquals(PlaylistLink.DeezerLoved("637006841"), PlaylistLink.find("https://www.deezer.com/es/profile/637006841/loved"))
        assertEquals(PlaylistLink.Deezer(true, "6155526"), PlaylistLink.find("https://www.deezer.com/album/6155526"))
        assertEquals(PlaylistLink.Short("https://link.deezer.com/s/30abc"), PlaylistLink.find("Escucha X en Deezer https://link.deezer.com/s/30abc"))
        assertEquals(
            PlaylistLink.Apple("https://music.apple.com/es/playlist/hits/pl.f4d1"),
            PlaylistLink.find("https://music.apple.com/es/playlist/hits/pl.f4d1?l=es"),
        )
        assertNull(PlaylistLink.find("https://open.spotify.com/track/$id"))
        assertNull(PlaylistLink.find("https://music.youtube.com/watch?v=abc"))
        assertNull(PlaylistLink.find("https://evil.example/open.spotify.com/playlist/$id"))
    }

    @Test
    fun readsSpotify() {
        val html =
            """<html><script id="__NEXT_DATA__" type="application/json">{"props":{"pageProps":{"state":{"data":{"entity":{
            "name":"Mi lista","coverArt":{"sources":[{"url":"small","width":60},{"url":"big","width":640}]},
            "trackList":[{"title":"Give Me Everything","subtitle":"Pitbull,${'\u00A0'}Ne-Yo","duration":252306}]}}}}}}</script></html>"""
        val list = parseSpotifyEmbed(html)!!
        assertEquals("Mi lista", list.name)
        assertEquals("big", list.cover)
        assertEquals(listOf(SourceSong("Give Me Everything", listOf("Pitbull", "Ne-Yo"), seconds = 252)), list.songs)
        assertEquals(false, list.partial)
        // What a private or deleted list answers.
        assertNull(parseSpotifyEmbed("""<script id="__NEXT_DATA__" type="application/json">{"props":{"pageProps":{"status":404}}}</script>"""))
    }

    @Test
    fun readsDeezer() {
        assertNull(parseDeezerHeader("""{"error":{"type":"DataException","message":"no data","code":800}}"""))
        assertEquals(DeezerHeader("Top", "c", 100, null), parseDeezerHeader("""{"title":"Top","picture_xl":"c","nb_tracks":100}"""))
        assertEquals(
            listOf(SourceSong("Columbia", listOf("Quevedo"), "DQE", 186)),
            parseDeezerSongs("""{"data":[{"title":"Columbia","duration":186,"artist":{"name":"Quevedo"},"album":{"title":"DQE"}}]}"""),
        )
        assertNull(parseDeezerSongs("""{"error":{"code":4}}"""))
        assertEquals(true, parseDeezerHeader("""{"title":"Canciones favoritas","nb_tracks":3,"is_loved_track":true}""")?.loved)
        assertEquals("22", parseDeezerLoved("""{"data":[{"id":11,"is_loved_track":false},{"id":22,"is_loved_track":true}]}"""))
        assertNull(parseDeezerLoved("""{"data":[{"id":11}]}"""))
    }

    @Test
    fun readsApple() {
        val html =
            """<script type="application/json" id="serialized-server-data">{"data":[{"data":{"sections":[
            {"itemKind":"containerDetailHeaderLockup","items":[{"title":"Hits","trackCount":3,"artwork":{"dictionary":{"url":"https://a/{w}x{h}bb.{f}"}},"subtitleLinks":[{"title":"Rosalía"}]}]},
            {"itemKind":"trackLockup","items":[{"title":"A","duration":208810,"artistName":"KAROL G, Judeline & rusowsky"},{"title":"B","duration":1000}]}]}}]}</script>"""
        val list = parseApplePage(html)!!
        assertEquals("https://a/544x544bb.jpg", list.cover)
        assertEquals(listOf("KAROL G", "Judeline", "rusowsky"), list.songs[0].artists)
        assertEquals(listOf("Rosalía"), list.songs[1].artists)
        assertTrue(list.partial)
    }

    @Test
    fun readsExportedFiles() {
        val exportify =
            "\uFEFF\"Track URI\",\"Track Name\",\"Artist Name(s)\",\"Album Name\",\"Duration (ms)\"\r\n" +
                "\"spotify:track:1\",\"Say \"\"Hi\"\", Bob\",\"Quevedo;Bizarrap\",\"X\",\"186000\"\r\n"
        assertEquals(
            listOf(SourcePlaylist("Lista", listOf(SourceSong("Say \"Hi\", Bob", listOf("Quevedo", "Bizarrap"), "X", 186)))),
            parsePlaylistText(exportify, "Lista"),
        )
        val several = "Track name,Artist name,Album,Playlist name\nA,B,C,Una\nD,E,F,Dos\nG,H,,Una"
        assertEquals(listOf("Una" to 2, "Dos" to 1), parsePlaylistText(several, "x").map { it.name to it.songs.size })
        assertEquals(208, parsePlaylistText("Título;Artista;Duración\nA;B;3:28", "x").single().songs.single().seconds)
    }

    @Test
    fun readsPastedLines() {
        val text = "1. Queen - Bohemian Rhapsody - Remastered 2011\nStand by Me by Ben E. King\n\nQuevedo\tColumbia\nsolo un título"
        assertEquals(
            listOf(
                SourceSong("Bohemian Rhapsody - Remastered 2011", listOf("Queen")),
                SourceSong("Stand by Me", listOf("Ben E. King")),
                SourceSong("Columbia", listOf("Quevedo")),
            ),
            parsePlaylistText(text, "x").single().songs,
        )
        assertTrue(parsePlaylistText("hola qué tal", "x").isEmpty())
        // A comma in a line is not a CSV without the columns a CSV names.
        assertEquals("Tití Me Preguntó", parsePlaylistText("Bad Bunny, otro - Tití Me Preguntó", "x").single().songs.single().title)
    }
}
