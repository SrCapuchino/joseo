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

package com.maxrave.data.librarycopy

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.maxrave.data.db.Converters
import com.maxrave.data.db.MusicDatabase
import com.maxrave.data.db.datasource.LocalDataSource
import com.maxrave.data.librarysync.SyncChangeRecorder
import com.maxrave.data.librarysync.SyncPrefs
import com.maxrave.data.repository.ImportRepositoryImpl
import com.maxrave.domain.data.entities.AlbumEntity
import com.maxrave.domain.data.entities.ArtistEntity
import com.maxrave.domain.data.entities.LocalPlaylistEntity
import com.maxrave.domain.data.entities.SongEntity
import com.maxrave.domain.manager.DataStoreManager
import com.maxrave.kotlinytmusicscraper.YouTube
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import java.lang.reflect.Proxy
import java.nio.file.Files
import kotlin.coroutines.Continuation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Two phones: real databases in memory and one folder, which is what Android's backup carries over. */
class LibraryCopyTest {
    private class Phone(
        root: String,
    ) {
        val stored = MutableStateFlow(mapOf<String, String>())
        val backups = MutableStateFlow(DataStoreManager.TRUE)
        val database = Room.inMemoryDatabaseBuilder<MusicDatabase>().addTypeConverter(Converters()).setDriver(BundledSQLiteDriver()).build()
        val source = LocalDataSource(database.getDatabaseDao(), database, SyncChangeRecorder(database.getSyncDao(), SyncPrefs(nothingPaired)))

        // Only what the copy reads of the settings.
        private val settings =
            Proxy.newProxyInstance(DataStoreManager::class.java.classLoader, arrayOf(DataStoreManager::class.java)) { _, method, args ->
                when (method.name) {
                    "getString" -> stored.map { it[args[0] as String] }
                    "getAutoBackupEnabled" -> backups
                    "putString" -> {
                        check(args.last() is Continuation<*>)
                        stored.value += (args[0] as String) to (args[1] as String)
                        Unit
                    }
                    else -> error(method.name)
                }
            } as DataStoreManager
        val copies = LibraryCopyRepositoryImpl(source, ImportRepositoryImpl(source, YouTube()), settings, FileSystem.SYSTEM, root)
    }

    private fun song(
        n: Int,
        liked: LocalDateTime? = null,
    ) = SongEntity(
        videoId = "v$n",
        artistName = listOf("Quevedo"),
        duration = "3:20",
        durationSeconds = 200,
        isAvailable = true,
        isExplicit = false,
        likeStatus = "",
        title = "Tema numero$n",
        videoType = "",
        category = null,
        resultType = null,
        liked = liked != null,
        favoriteAt = liked,
    )

    private val older = LocalDateTime(2026, 3, 1, 10, 0)
    private val newer = LocalDateTime(2026, 9, 1, 10, 0)

    @Test
    fun `a lost phone's library comes back on the next one`() =
        runBlocking {
            val root = Files.createTempDirectory("copy").toOkioPath()
            val old = Phone(root.toString())
            old.source.insertSongs(listOf(song(1, older), song(2), song(3), song(4, newer)))
            old.source.insertLocalPlaylistWithTracks(LocalPlaylistEntity(title = "Verano", thumbnail = "/data/cover.jpg", tracks = listOf("v3", "v2")), listOf("v3", "v2"))
            old.source.insertArtist(ArtistEntity("UC1", "Quevedo", null, followed = true, followedAt = older))
            old.source.insertAlbum(AlbumEntity("MPRE1", audioPlaylistId = "OLAK", description = "", duration = null, durationSeconds = 0, thumbnails = null, title = "Disco", trackCount = 9, type = "Album", year = "2025", liked = true))
            assertTrue(old.copies.save())
            assertNotNull(old.copies.savedAt.first())
            assertNull(old.copies.waiting(), "its own copy is not offered back")
            assertFalse(old.copies.save(), "just saved")
            assertTrue(old.copies.save(now = true))

            val new = Phone(root.toString())
            // The new, empty phone must not write over the copy before it is offered.
            assertFalse(new.copies.save(now = true))
            val waiting = assertNotNull(new.copies.waiting())
            assertEquals(listOf(1, 2, 1), listOf(waiting.playlists, waiting.likes, waiting.artists))
            assertTrue(new.copies.restore())

            assertEquals(listOf("v4" to newer, "v1" to older), new.source.getLikedSongs(10, 0).map { it.videoId to it.favoriteAt })
            val playlist = new.source.getAllLocalPlaylists(10, 0).single()
            assertEquals("Verano", playlist.title)
            assertEquals(listOf("v3", "v2"), playlist.tracks)
            assertNull(playlist.thumbnail, "a cover of the other phone's gallery is not here")
            assertEquals(listOf("UC1"), new.source.getFollowedArtists(10, 0).map { it.channelId })
            assertEquals(listOf("MPRE1"), new.source.getLikedAlbums(10, 0).map { it.browseId })
            assertNull(new.copies.waiting())
            assertTrue(new.copies.save())
            old.database.close()
            new.database.close()
        }

    @Test
    fun `restoring adds to what is there and repeats nothing`() =
        runBlocking {
            val root = Files.createTempDirectory("copy").toOkioPath()
            val old = Phone(root.toString())
            old.source.insertSongs((1..3).map { song(it) })
            old.source.insertLocalPlaylistWithTracks(LocalPlaylistEntity(title = "Verano", tracks = listOf("v1", "v2", "v3")), listOf("v1", "v2", "v3"))
            old.copies.save()
            val new = Phone(root.toString())
            new.source.insertSongs(listOf(song(1), song(9, newer)))
            new.source.insertLocalPlaylistWithTracks(LocalPlaylistEntity(title = "Verano", tracks = listOf("v1")), listOf("v1"))
            assertTrue(new.copies.restore())
            assertEquals(listOf("v1", "v2", "v3"), new.source.getAllLocalPlaylists(10, 0).single().tracks)
            assertEquals(listOf("v9"), new.source.getLikedSongs(10, 0).map { it.videoId })
            old.database.close()
            new.database.close()
        }

    @Test
    fun `backups turned off leave no copy behind and an empty library writes none`() =
        runBlocking {
            val root = Files.createTempDirectory("copy").toOkioPath()
            val phone = Phone(root.toString())
            assertFalse(phone.copies.save(now = true))
            phone.source.insertSongs(listOf(song(1, newer)))
            assertTrue(phone.copies.save(now = true))
            phone.backups.value = DataStoreManager.FALSE
            assertFalse(phone.copies.save(now = true))
            assertTrue(FileSystem.SYSTEM.list(root / "nube").isEmpty())
            assertNull(phone.copies.savedAt.first())
            phone.database.close()
        }

    private companion object {
        val nothingPaired =
            object : DataStore<Preferences> {
                override val data: Flow<Preferences> = flowOf(emptyPreferences())

                override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) = transform(emptyPreferences())
            }
    }
}
