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

package com.maxrave.data.librarysync

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.maxrave.data.db.Converters
import com.maxrave.data.db.MusicDatabase
import com.maxrave.data.db.datasource.LocalDataSource
import com.maxrave.domain.data.entities.LocalPlaylistEntity
import com.maxrave.domain.data.entities.SongEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.simpmusic.loginsync.MailSlot
import org.simpmusic.loginsync.Mailbox
import org.simpmusic.loginsync.newPairingKey
import org.simpmusic.loginsync.toKeyHex
import java.io.File
import java.net.URI
import java.nio.file.Files
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

// Added for Joseo: a phone and a computer, each with its own database and folder.
class TwoDevicesTest {
    private class MemoryStore : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = state

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences = transform(state.value).also { state.value = it }
    }

    private class Device(
        home: File,
    ) {
        val folder = File(home, "con espacios/playlist_covers")
        val database = Room.inMemoryDatabaseBuilder<MusicDatabase>().addTypeConverter(Converters()).setDriver(BundledSQLiteDriver()).build()
        val dao = database.getSyncDao()
        val prefs = SyncPrefs(MemoryStore())
        val local = LocalDataSource(database.getDatabaseDao(), database, SyncChangeRecorder(dao, prefs))
        val covers = SyncCovers(dao, folder.toOkioPath(), FileSystem.SYSTEM)
        val engine = SyncEngine(dao, prefs, SyncApplier(dao, local, covers), SyncedSettings(MemoryStore(), prefs), covers)

        /** As the cover picker does. */
        fun pick(bytes: ByteArray): String =
            File(folder.apply { mkdirs() }, "cover_${bytes.contentHashCode().toUInt()}.jpg").apply { writeBytes(bytes) }.toURI().toString()

        suspend fun songs() {
            local.insertSongs(
                (1..5).map {
                    SongEntity(
                        videoId = "v$it", artistName = listOf("Quevedo"), duration = "3:20", durationSeconds = 200, isAvailable = true, isExplicit = false,
                        likeStatus = "", title = "Tema $it", videoType = "", category = null, resultType = null,
                    )
                },
            )
        }

        suspend fun playlist(
            title: String,
            cover: String?,
        ) = local.insertLocalPlaylistWithTracks(LocalPlaylistEntity(title = title, thumbnail = cover, tracks = listOf("v1", "v2")), listOf("v1", "v2"))

        suspend fun find(title: String) = dao.localPlaylists().single { it.title == title }

        suspend fun picture(title: String): ByteArray? = find(title).thumbnail?.let { File(URI(it)) }?.takeIf { it.exists() }?.readBytes()
    }

    private val home = Files.createTempDirectory("joseo-sync").toFile()

    private fun picture(size: Int = 40_000) = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte()) + Random.nextBytes(size)

    private fun test(block: suspend (phone: Device, computer: Device) -> Unit) =
        runBlocking {
            val phone = Device(File(home, "phone"))
            val computer = Device(File(home, "computer"))
            try {
                phone.songs()
                computer.songs()
                block(phone, computer)
            } finally {
                phone.database.close()
                computer.database.close()
                home.deleteRecursively()
            }
        }

    private suspend fun pair(
        phone: Device,
        computer: Device,
    ): String {
        val key = newPairingKey().toKeyHex()
        computer.engine.startHostLog()
        val phoneId = phone.prefs.deviceId()
        val computerId = computer.prefs.deviceId()
        computer.prefs.update { it.copy(phones = listOf(PairedPhone(phoneId, "Móvil", "Android", key, 0))) }
        phone.prefs.update { it.copy(desktop = PairedDesktop(computerId, "PC", "Windows", key, 1, "h", listOf("h"))) }
        phone.engine.startPhoneOutbox()
        return key
    }

    private suspend fun together(
        phone: Device,
        computer: Device,
    ): Int {
        var rounds = 0
        do {
            val request = overTheWire(phone.engine.nextRequest())
            val reply = computer.engine.handle(request, "Móvil", 0) {}
            rounds++
        } while (phone.engine.applyReply(request, reply, "PC") {} && rounds < 20)
        return rounds
    }

    private fun overTheWire(request: SyncRequest) = syncJson.decodeFromString(SyncRequest.serializer(), syncJson.encodeToString(SyncRequest.serializer(), request))

    @Test
    fun coversGoBothWays() =
        test { phone, computer ->
            val mine = picture()
            val theirs = picture()
            phone.playlist("Del móvil", phone.pick(mine))
            phone.playlist("Con enlace", "https://example.com/a.jpg")
            pair(phone, computer)
            computer.playlist("Del PC", computer.pick(theirs))
            assertTrue(together(phone, computer) < 6)
            assertContentEquals(mine, computer.picture("Del móvil"))
            assertContentEquals(theirs, phone.picture("Del PC"))
            assertEquals("https://example.com/a.jpg", computer.find("Con enlace").thumbnail)
            assertContentEquals(mine, phone.picture("Del móvil"), "its own must stay")
            assertEquals(1, together(phone, computer), "nothing left to say")

            val changed = picture()
            computer.local.updateLocalPlaylistThumbnail(computer.pick(changed), computer.find("Del móvil").id)
            together(phone, computer)
            assertContentEquals(changed, phone.picture("Del móvil"))
        }

    @Test
    fun aPlaylistSentWithTheOtherDevicesPathIsMended() =
        test { phone, computer ->
            pair(phone, computer)
            val mine = picture()
            val name = File(URI(phone.pick(mine))).name
            // What versions before this one left behind.
            computer.playlist("Vieja", "file:/data/user/0/com.musiquita.player/files/playlist_covers/$name")
            together(phone, computer)
            assertContentEquals(mine, computer.picture("Vieja"))
            assertContentEquals(mine, phone.picture("Vieja"))
        }

    @Test
    fun aPictureNobodyHasDoesNotKeepThemTalking() =
        test { phone, computer ->
            phone.playlist("Perdida", "file:/data/user/0/x/playlist_covers/cover_123.jpg")
            pair(phone, computer)
            assertTrue(together(phone, computer) <= 3)
            assertEquals(1, together(phone, computer))
        }

    @Test
    fun onlyPicturesWithPlainNamesAreSaved() =
        test { phone, _ ->
            val fine = picture()
            phone.covers.store(
                listOf(
                    CoverWire("../fuera.jpg", kotlin.io.encoding.Base64.encode(fine)),
                    CoverWire("cover_1.jpg", kotlin.io.encoding.Base64.encode("no".repeat(50).encodeToByteArray())),
                    CoverWire("cover_2.jpg", kotlin.io.encoding.Base64.encode(fine)),
                ),
            )
            assertEquals(listOf("cover_2.jpg"), phone.folder.list()!!.toList())
        }

    private class MemoryMailbox : Mailbox {
        val slots = MailSlot.entries.associateWith { MutableStateFlow<ByteArray?>(null) }
        var puts = 0

        override suspend fun put(
            slot: MailSlot,
            plain: ByteArray,
        ) {
            puts++
            slots.getValue(slot).value = plain
        }

        override suspend fun get(slot: MailSlot) = slots.getValue(slot).value

        override suspend fun remove(slot: MailSlot) {
            slots.getValue(slot).value = null
        }

        override fun watch(slot: MailSlot): Flow<ByteArray?> = slots.getValue(slot).map { it }
    }

    /** Set to a database's address (the emulator's, or the real one) to run the same thing through it. */
    private fun mailbox(
        key: String,
        phoneId: String,
    ): Mailbox = System.getenv("JOSEO_MAILBOX")?.let { mailboxFor(it, key, phoneId) } ?: MemoryMailbox()

    private suspend fun eventually(
        what: String,
        done: suspend () -> Boolean,
    ) = try {
        withTimeout(15_000) { while (!done()) delay(50) }
    } catch (e: Exception) {
        throw AssertionError("never: $what", e)
    }

    @Test
    fun throughTheMailboxThoughTheyAreNeverOnTogether() =
        test { phone, computer ->
            kotlinx.coroutines.coroutineScope {
                val key = pair(phone, computer)
                val box = mailbox(key, phone.prefs.deviceId())
                val remote = MailboxPhone(phone.engine, phone.prefs, waitForAnswer = 400.milliseconds, lookEvery = 50.milliseconds)
                val patient = MailboxPhone(phone.engine, phone.prefs, waitForAnswer = 10.seconds, lookEvery = 100.milliseconds)

                fun computerOn() =
                    launch(Dispatchers.Default) {
                        MailboxHost(computer.dao, lookEvery = 100.milliseconds, settle = 100.milliseconds)
                            .serve(box, { computer.engine.handle(it, "Móvil", 0) {} }, {})
                    }

                // The computer is off.
                val mine = picture()
                phone.playlist("Del móvil", phone.pick(mine))
                assertEquals(MailboxPhone.Outcome.LEFT, remote.round(box, "PC") {})
                assertTrue(computer.dao.localPlaylists().isEmpty())

                // The phone is away when it comes on.
                var on = computerOn()
                eventually("the computer has the playlist") { computer.dao.localPlaylists().any { it.title == "Del móvil" } }
                val theirs = picture()
                computer.playlist("Del PC", computer.pick(theirs))
                delay(2_000)
                on.cancel()

                // And off again when the phone looks.
                remote.round(box, "PC") {}
                assertNotNull(phone.dao.localPlaylists().find { it.title == "Del PC" }, "left waiting by the computer")
                assertEquals(0, phone.dao.pending(10).size, "all taken")

                // Both on: the pictures, which each side asks for, get there too.
                on = computerOn()
                eventually("pictures on both sides") {
                    patient.round(box, "PC") {}
                    computer.picture("Del móvil") contentEquals mine && phone.picture("Del PC") contentEquals theirs
                }
                assertEquals(MailboxPhone.Outcome.NOTHING_NEW, patient.round(box, "PC") {})
                if (box is MemoryMailbox) {
                    val before = box.puts
                    repeat(3) { patient.round(box, "PC") {} }
                    delay(500)
                    assertEquals(before, box.puts, "with nothing new, nothing is written")
                }

                // Face to face for a while, and back.
                computer.playlist("Otra", null)
                delay(600)
                together(phone, computer)
                patient.refresh(box)
                assertNull(box.get(MailSlot.ANSWER))
                computer.playlist("Y otra", null)
                eventually("it goes on") {
                    patient.round(box, "PC") {}
                    phone.dao.localPlaylists().any { it.title == "Y otra" }
                }
                assertEquals(5, phone.dao.localPlaylists().size + 1)
                assertEquals(4, computer.dao.localPlaylists().size)

                // Still on, the computer could answer over its own goodbye.
                on.cancelAndJoin()
                box.leaveGoodbye(MailSlot.ANSWER)
                assertEquals(MailboxPhone.Outcome.GONE, patient.round(box, "PC") {})
                MailSlot.entries.forEach { box.remove(it) }
            }
        }
}
