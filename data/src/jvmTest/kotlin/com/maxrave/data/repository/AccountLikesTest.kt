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

package com.maxrave.data.repository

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
import com.maxrave.domain.data.entities.SongEntity
import com.maxrave.domain.repository.AccountLikes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

/** The likes of an account coming over, against a real database in memory and pages made up here. */
class AccountLikesTest {
    private val nothingPaired =
        object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flowOf(emptyPreferences())

            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) = transform(emptyPreferences())
        }

    private fun song(id: String) =
        SongEntity(
            videoId = id,
            artistName = listOf("Quevedo"),
            duration = "3:20",
            durationSeconds = 200,
            isAvailable = true,
            isExplicit = false,
            likeStatus = "",
            title = "Tema $id",
            videoType = "",
            category = null,
            resultType = null,
        )

    private fun withLibrary(test: suspend (LocalDataSource) -> Unit) =
        runBlocking {
            val database = Room.inMemoryDatabaseBuilder<MusicDatabase>().addTypeConverter(Converters()).setDriver(BundledSQLiteDriver()).build()
            try {
                test(LocalDataSource(database.getDatabaseDao(), database, SyncChangeRecorder(database.getSyncDao(), SyncPrefs(nothingPaired))))
            } finally {
                database.close()
            }
        }

    /** [pages] of ids; each one's token is the position of the next. */
    private fun pages(vararg pages: String): LikesReader =
        { next ->
            val at = next?.toInt() ?: 0
            LikesPage(pages[at].split(' ').filter { it.isNotEmpty() }.map(::song), if (at + 1 < pages.size) "${at + 1}" else null)
        }

    private suspend fun LocalDataSource.bring(read: LikesReader) = AccountLikesRepositoryImpl(this, { true }, read).bring().last()

    private suspend fun LocalDataSource.likes() = getLikedSongs(100, 0).joinToString(" ") { it.videoId }

    @Test
    fun `likes keep YouTube's order and nothing repeats`() =
        withLibrary { library ->
            assertEquals(AccountLikes.Done(added = 5, already = 0, whole = true), library.bring(pages("a b c", "c d", "e")))
            assertEquals("a b c d e", library.likes())
            assertEquals(AccountLikes.Done(added = 0, already = 5, whole = true), library.bring(pages("a b c", "c d", "e")))
        }

    @Test
    fun `new ones go on top and old ones under what was liked here`() =
        withLibrary { library ->
            library.insertSong(song("mine"))
            library.updateLiked(1, "mine", LocalDateTime(2026, 1, 1, 12, 0))
            library.bring(pages("a b"))
            assertEquals("mine a b", library.likes())
            assertEquals(AccountLikes.Done(added = 2, already = 2, whole = true), library.bring(pages("x a b y")))
            assertEquals("x mine a b y", library.likes())
        }

    @Test
    fun `a song already stored but not liked becomes liked`() =
        withLibrary { library ->
            library.insertSong(song("a"))
            library.updateLiked(0, "a")
            library.bring(pages("a"))
            assertEquals("a", library.likes())
        }

    @Test
    fun `what arrived before the connection was lost is saved`() =
        withLibrary { library ->
            val good = pages("a b", "c")
            assertEquals(AccountLikes.Done(added = 2, already = 0, whole = false), library.bring { if (it == null) good(it) else error("offline") })
            assertEquals(AccountLikes.Done(added = 1, already = 2, whole = true), library.bring(good))
            assertEquals("a b c", library.likes())
        }

    @Test
    fun `it says why there is nothing`() =
        withLibrary { library ->
            assertEquals(AccountLikes.Nothing, library.bring(pages("")))
            assertEquals(AccountLikes.NoConnection, library.bring { error("offline") })
            assertEquals(AccountLikes.SignedOut, AccountLikesRepositoryImpl(library, { false }, pages("a")).bring().last())
        }

    @Test
    fun `a token that repeats does not go round for ever`() =
        withLibrary { library ->
            assertEquals(AccountLikes.Done(added = 1, already = 0, whole = true), library.bring { LikesPage(listOf(song("a")), "same") })
        }
}
