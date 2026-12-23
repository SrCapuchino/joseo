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

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.paging.PagingSource
import com.maxrave.data.paging.LocalPlaylistTimeBasedPagingSource
import androidx.room.Room
import com.maxrave.domain.utils.FilterState
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.maxrave.data.db.Converters
import com.maxrave.data.db.MusicDatabase
import com.maxrave.data.db.datasource.LocalDataSource
import com.maxrave.data.librarysync.SyncChangeRecorder
import com.maxrave.data.librarysync.SyncPrefs
import com.maxrave.domain.data.entities.LocalPlaylistEntity
import com.maxrave.domain.data.entities.SongEntity
import com.maxrave.domain.data.model.importdata.ImportResult
import com.maxrave.domain.repository.ImportProgress
import com.maxrave.kotlinytmusicscraper.YouTube
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Added for Joseo: importing a playlist again, against a real database in memory. Every song is already
 * in one of the two playlists, so nothing is ever searched and the test never reaches YouTube.
 */
class ImportAgainTest {
    private val nothingPaired =
        object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flowOf(emptyPreferences())

            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) = transform(emptyPreferences())
        }

    private fun song(n: Int) =
        SongEntity(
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
        )

    @Test
    fun `importing again adds what was missing and repeats nothing`() =
        runBlocking {
            val database = Room.inMemoryDatabaseBuilder<MusicDatabase>().addTypeConverter(Converters()).setDriver(BundledSQLiteDriver()).build()
            val dao = database.getDatabaseDao()
            val source = LocalDataSource(dao, database, SyncChangeRecorder(database.getSyncDao(), SyncPrefs(nothingPaired)))
            source.insertSongs((1..5).map(::song))
            val first = source.insertLocalPlaylistWithTracks(LocalPlaylistEntity(title = "Verano", tracks = listOf("v1", "v2", "v3")), listOf("v1", "v2", "v3"))
            val second = source.insertLocalPlaylistWithTracks(LocalPlaylistEntity(title = "Fiesta", tracks = listOf("v4", "v5")), listOf("v4", "v5"))

            val songs = (1..5).joinToString { """{"key":"k$it","title":"Tema numero$it","artistName":["Quevedo"],"durationSeconds":200}""" }
            val file =
                """{"songs":[$songs],"playlists":[
                {"title":"verano ","keys":["k4","k1","k2","k3"]},{"title":"Fiesta","keys":["k4","k5"]}]}"""

            suspend fun run(): ImportResult {
                val end = ImportRepositoryImpl(source, YouTube()).import(file, "bad file").last()
                return (end as ImportProgress.Success).result
            }

            assertEquals(1, run().added)
            assertEquals(0, run().added)
            assertEquals(2, source.getAllLocalPlaylists(10, 0).size)
            assertEquals(listOf("v1", "v2", "v3", "v4"), source.getLocalPlaylist(first)?.tracks)
            assertEquals(listOf("v4", "v5"), source.getLocalPlaylist(second)?.tracks)
            assertEquals(listOf("v1" to 0, "v2" to 1, "v3" to 2, "v4" to 3), dao.getPlaylistPairSong(first, 10, 0).map { it.songId to it.position })
            database.close()
        }

    @Test
    fun `a list can go to the likes, in its own order and without a playlist`() =
        runBlocking {
            val database = Room.inMemoryDatabaseBuilder<MusicDatabase>().addTypeConverter(Converters()).setDriver(BundledSQLiteDriver()).build()
            val dao = database.getDatabaseDao()
            val source = LocalDataSource(dao, database, SyncChangeRecorder(database.getSyncDao(), SyncPrefs(nothingPaired)))
            source.insertSongs((1..2).map(::song))
            source.likeInOrder(listOf("v1", "v2"))
            val importer = ImportRepositoryImpl(source, YouTube())

            // Songs that come with their ids.
            val songs = (1..5).joinToString { """{"videoId":"v$it","title":"Tema numero$it","artistName":["Quevedo"],"durationSeconds":200}""" }
            val file = """{"songs":[$songs],"playlists":[{"title":"Favoritas","videoIds":["v5","v4","v1","v3"]}]}"""
            val first = (importer.import(file, "bad file", toLikes = true).last() as ImportProgress.Success).result
            assertEquals(3, first.liked)
            assertEquals(listOf("v5", "v4", "v1", "v2", "v3"), source.allLikedSongs().sortedByDescending { it.favoriteAt }.map { it.videoId })
            assertEquals(0, source.getAllLocalPlaylists(10, 0).size)

            // Songs named by another service, all of them liked already: nothing to search, nothing new.
            val named = (3..5).joinToString { """{"key":"k$it","title":"Tema numero$it","artistName":["Quevedo"],"durationSeconds":200}""" }
            val link = """{"songs":[$named],"playlists":[{"title":"Canciones favoritas","keys":["k5","k4","k3"]}]}"""
            val again = (importer.import(link, "bad file", toLikes = true).last() as ImportProgress.Success).result
            assertEquals(0 to 3, again.liked to again.songsImported)
            assertEquals(5, source.allLikedSongs().size)
            assertEquals(0, source.getAllLocalPlaylists(10, 0).size)
            database.close()
        }

    @Test
    fun `a long imported playlist shows every song`() =
        runBlocking {
            val database = Room.inMemoryDatabaseBuilder<MusicDatabase>().addTypeConverter(Converters()).setDriver(BundledSQLiteDriver()).build()
            val dao = database.getDatabaseDao()
            val source = LocalDataSource(dao, database, SyncChangeRecorder(database.getSyncDao(), SyncPrefs(nothingPaired)))
            source.insertSongs((1..259).map(::song))
            val ids = (1..259).map { "v$it" }
            val id = source.insertLocalPlaylistWithTracks(LocalPlaylistEntity(title = "Larga", tracks = ids), ids)

            suspend fun shown(filter: FilterState): List<String> {
                val pages = LocalPlaylistTimeBasedPagingSource(id, filter, source)
                val found = mutableListOf<String>()
                var key: Long? = null
                do {
                    val page = pages.load(PagingSource.LoadParams.Refresh(key, 100, false)) as PagingSource.LoadResult.Page
                    found += page.data.map { it.first.videoId }
                    key = page.nextKey
                } while (key != null)
                return found
            }

            // What the friend saw: every song written in the same instant, so only the first page.
            assertEquals(50, shown(FilterState.OlderFirst).size)
            source.spreadPlaylistTimes(id)
            assertEquals(ids, shown(FilterState.OlderFirst))
            assertEquals(ids.reversed(), shown(FilterState.NewerFirst))
            val times = dao.getAllPlaylistPairSongByPosition(id).map { it.inPlaylist }
            source.spreadPlaylistTimes(id)
            assertEquals(times, dao.getAllPlaylistPairSongByPosition(id).map { it.inPlaylist })
            database.close()
        }
}
