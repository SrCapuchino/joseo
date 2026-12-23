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

import com.maxrave.domain.data.entities.SongEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SharedPlaylistTest {
    private fun song(
        id: String,
        title: String,
        cover: String? = "https://lh3.googleusercontent.com/abc=w544-h544",
    ) = SongEntity(
        videoId = id,
        title = title,
        artistName = listOf("Quevedo", "Bizarrap"),
        artistId = listOf("UCaaaa", "UCbbbb"),
        duration = "3:20",
        durationSeconds = 200,
        isAvailable = true,
        isExplicit = true,
        likeStatus = "LIKE",
        thumbnails = cover,
        videoType = "MUSIC_VIDEO_TYPE_ATV",
        category = null,
        resultType = null,
        liked = true,
        totalPlayTime = 77,
    )

    @Test
    fun `what one phone sends is what the other reads`() {
        val text = writeSharedPlaylist("Verano \"26\" 🌞", null, listOf(song("aaaaaaaaaaa", "Columbia"), song("bbbbbbbbbbb", "Playa del Inglés")))
        val list = assertNotNull(readSharedPlaylists(text)).single()
        assertEquals("Verano \"26\" 🌞", list.name)
        assertEquals(listOf("Columbia", "Playa del Inglés"), list.songs.map { it.title })
        val exact = assertNotNull(list.exact)
        assertEquals(listOf("aaaaaaaaaaa", "bbbbbbbbbbb"), exact.playlists.single().videoIds)
        assertEquals(listOf("Quevedo", "Bizarrap"), exact.songs.first().artistName)
        assertEquals("https://lh3.googleusercontent.com/abc=w544-h544", list.cover)
    }

    @Test
    fun `nothing about the sender goes in the file`() {
        val text = writeSharedPlaylist("Lista", "/data/user/0/com.musiquita.player/files/cover.jpg", listOf(song("aaaaaaaaaaa", "Columbia")))
        listOf("LIKE", "liked", "totalPlayTime", "favoriteAt", "/data/").forEach { assertTrue(it !in text, it) }
    }

    @Test
    fun `other files are left to the other readers`() {
        assertNull(readSharedPlaylists("https://open.spotify.com/playlist/abc"))
        assertNull(readSharedPlaylists("Track Name,Artist Name\nColumbia,Quevedo"))
        assertNull(readSharedPlaylists("""{"songs":[],"playlists":[]}"""))
        assertNull(readSharedPlaylists("{ this is not json"))
        assertNull(readSharedPlaylists("""{"joseo":"x","songs":3}"""))
        assertNull(readSharedPlaylists("PK\u0003\u0004 a zip"))
    }

    @Test
    fun `a file made by somebody else brings only what is right`() {
        val text =
            """{"joseo":1,"songs":[
            {"videoId":"aaaaaaaaaaa","title":"Good","thumbnails":"https://evil.example/ytimg.com/x.jpg","durationSeconds":-5},
            {"videoId":"../../etc","title":"Bad id"},
            {"videoId":"ccccccccccc","title":"Spoofed host","thumbnails":"https://eviLgoogleusercontent.com/x"},
            {"videoId":"ddddddddddd","title":"${"x".repeat(5000)}"}],
            "playlists":[{"title":"P","thumbnail":"http://i.ytimg.com/a.jpg","videoIds":["aaaaaaaaaaa","../../etc","ccccccccccc","ddddddddddd","zzzzzzzzzzz","aaaaaaaaaaa"]}]}"""
        val list = assertNotNull(readSharedPlaylists(text)).single()
        val songs = assertNotNull(list.exact).songs
        assertEquals(listOf("aaaaaaaaaaa", "ccccccccccc", "ddddddddddd"), songs.map { it.videoId })
        assertTrue(songs.all { it.thumbnails == null })
        assertEquals(0, songs.first().durationSeconds)
        assertEquals(300, songs.last().title.length)
        assertNull(list.cover)
    }

    @Test
    fun `any playlist name makes a file name`() {
        assertEquals("AC DC rock.joseo", sharedPlaylistFileName("AC/DC: rock"))
        assertEquals("playlist.joseo", sharedPlaylistFileName("///"))
        assertEquals("playlist.joseo", sharedPlaylistFileName(".."))
    }
}
