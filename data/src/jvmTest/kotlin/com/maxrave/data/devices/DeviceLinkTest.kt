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

package com.maxrave.data.devices

import com.maxrave.data.librarysync.mailboxFor
import com.maxrave.domain.repository.DeviceAnswer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.simpmusic.loginsync.MailSlot
import org.simpmusic.loginsync.Mailbox
import org.simpmusic.loginsync.newPairingKey
import org.simpmusic.loginsync.toKeyHex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Two devices of one listener, each with a player made of paper. */
class DeviceLinkTest {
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

    private class PaperPlayer : DevicePlayer {
        val version = MutableStateFlow(0)
        override val changes: Flow<Any?> = version
        override var inRoom = false
        var canStart = true
        var queue: LiveQueue? = null
        var place = 0
        var playing = false
        private var from = 0L
        private var since = TimeSource.Monotonic.markNow()

        val position get() = from + if (playing) since.elapsedNow().inWholeMilliseconds else 0

        fun put(
            queue: LiveQueue?,
            place: Int,
            position: Long,
            playing: Boolean,
        ) {
            this.queue = queue
            this.place = place
            from = position
            since = TimeSource.Monotonic.markNow()
            this.playing = playing
            version.value++
        }

        override suspend fun now() = queue?.let { DevicePlayer.Playing(it.songs[place], playing, position, 200_000) }

        override suspend fun queue() = queue

        override suspend fun play(
            queue: LiveQueue,
            place: Int,
            position: Long,
            playing: Boolean,
        ): Boolean {
            put(queue, place, position, playing)
            return true
        }

        override suspend fun order(kind: OrderKind) =
            when (kind) {
                OrderKind.PAUSE -> put(queue, place, position, false)
                OrderKind.PLAY -> put(queue, place, position, true)
                OrderKind.NEXT -> put(queue, place + 1, 0, playing)
                else -> Unit
            }
    }

    private fun songs(count: Int = 12) = LiveQueue("k$count", List(count) { LiveSong("v$it", "Tema $it", listOf(LiveName("Quevedo")), seconds = 200) }, "Mi lista")

    private class Pair(
        val phone: DeviceLink,
        val computer: DeviceLink,
        val onPhone: PaperPlayer,
        val onComputer: PaperPlayer,
        val live: Mailbox,
    )

    /** With JOSEO_MAILBOX set (the emulator's address) everything goes through a real database. */
    private fun pair(): Pair {
        val key = newPairingKey().toKeyHex()

        fun box(purpose: String): () -> Mailbox {
            val url = System.getenv("JOSEO_MAILBOX") ?: return MemoryMailbox().let { { it } }
            return { mailboxFor(url, key, "phone", purpose)!! }
        }
        val live = box("joseo-live-v1")
        val queues = box("joseo-queue-v1")
        val onPhone = PaperPlayer()
        val onComputer = PaperPlayer()

        fun link(
            mine: MailSlot,
            theirs: MailSlot,
            player: PaperPlayer,
        ) = DeviceLink(live(), queues(), mine, theirs, player, canStart = { player.canStart }, settle = 30.milliseconds, patience = 3.seconds, checkEvery = 200.milliseconds)
        return Pair(link(MailSlot.REQUEST, MailSlot.ANSWER, onPhone), link(MailSlot.ANSWER, MailSlot.REQUEST, onComputer), onPhone, onComputer, live())
    }

    private fun test(block: suspend CoroutineScope.(Pair) -> Unit) = runBlocking { block(pair()) }

    private suspend fun eventually(
        what: String,
        done: suspend () -> Boolean,
    ) {
        withTimeoutOrNull(8_000) { while (!done()) delay(20) } ?: throw AssertionError("never: $what")
    }

    private fun CoroutineScope.on(link: DeviceLink): Job = launch(Dispatchers.Default) { link.run() }

    @Test
    fun theMusicGoesFromThePhoneToTheComputerAndStopsOnThePhone() =
        test { p ->
            val jobs = listOf(on(p.phone), on(p.computer))
            p.onPhone.put(songs(), 3, 61_000, true)
            eventually("the computer hears of it") { p.computer.other.value?.song?.id == "v3" }

            assertEquals(DeviceAnswer.DONE, p.computer.bringHere())
            assertEquals("v3", p.onComputer.queue!!.songs[p.onComputer.place].id)
            assertEquals(12, p.onComputer.queue!!.songs.size)
            assertTrue(p.onComputer.playing)
            assertTrue(p.onComputer.position in 61_000..66_000, "at ${p.onComputer.position}")
            eventually("the phone stops") { !p.onPhone.playing }
            jobs.forEach { it.cancelAndJoin() }
        }

    @Test
    fun sendingItThereStopsHereOnlyOnceItSoundsThere() =
        test { p ->
            p.onPhone.put(songs(), 5, 30_000, true)
            val phone = on(p.phone)
            assertEquals(DeviceAnswer.NO_ANSWER, p.phone.sendThere(), "nobody there")
            assertTrue(p.onPhone.playing, "it must go on here")

            val computer = on(p.computer)
            delay(300)
            assertNull(p.onComputer.queue, "an order that found nobody is given up, not carried out later")
            assertEquals(DeviceAnswer.DONE, p.phone.sendThere())
            assertEquals("v5", p.onComputer.queue!!.songs[p.onComputer.place].id)
            assertTrue(p.onComputer.playing)
            assertFalse(p.onPhone.playing)
            listOf(phone, computer).forEach { it.cancelAndJoin() }
        }

    @Test
    fun whatAClosedPhoneHadOnCanStillBeTaken() =
        test { p ->
            val phone = on(p.phone)
            p.onPhone.put(songs(), 2, 90_000, true)
            eventually("told") { p.live.get(MailSlot.REQUEST)?.decodeToString()?.contains("\"v2\"") == true }
            p.onPhone.put(p.onPhone.queue, 2, 95_000, false)
            delay(200)
            phone.cancelAndJoin()

            val computer = on(p.computer)
            eventually("read") { p.computer.other.value != null }
            assertFalse(p.computer.other.value!!.open)
            assertTrue(p.computer.other.value!!.heardAt > 0)
            assertEquals(DeviceAnswer.DONE, p.computer.bringHere())
            assertEquals("v2", p.onComputer.queue!!.songs[p.onComputer.place].id)
            assertEquals(12, p.onComputer.queue!!.songs.size)
            assertTrue(p.onComputer.position in 95_000..99_000, "at ${p.onComputer.position}")
            computer.cancelAndJoin()
        }

    @Test
    fun theButtonsWorkFromTheOtherDevice() =
        test { p ->
            val jobs = listOf(on(p.phone), on(p.computer))
            p.onComputer.put(songs(), 0, 0, true)
            eventually("known") { p.phone.other.value?.song != null }
            assertEquals(DeviceAnswer.DONE, p.phone.ask(OrderKind.NEXT))
            assertEquals(1, p.onComputer.place)
            assertEquals(DeviceAnswer.DONE, p.phone.ask(OrderKind.PAUSE))
            assertFalse(p.onComputer.playing)
            assertEquals(DeviceAnswer.DONE, p.phone.ask(OrderKind.PING))
            eventually("shown paused") { p.phone.other.value?.playing == false && p.phone.other.value?.song?.id == "v1" }
            p.onComputer.inRoom = true
            assertEquals(DeviceAnswer.IN_A_ROOM, p.phone.ask(OrderKind.NEXT))
            assertEquals(1, p.onComputer.place)
            jobs.forEach { it.cancelAndJoin() }
        }

    @Test
    fun aSilentPhoneInAPocketIsNotAskedToStartMusic() =
        test { p ->
            p.onPhone.canStart = false
            p.onComputer.put(songs(), 1, 0, true)
            val jobs = listOf(on(p.phone), on(p.computer))
            eventually("known") { p.computer.other.value != null }
            assertFalse(p.computer.other.value!!.open)
            assertEquals(DeviceAnswer.NO_ANSWER, p.computer.sendThere())
            assertTrue(p.onComputer.playing)
            assertNull(p.onPhone.queue)
            jobs.forEach { it.cancelAndJoin() }
        }

    @Test
    fun itSaysNothingWhileNothingChanges() =
        test { p ->
            val live = p.live as? MemoryMailbox ?: return@test
            p.onPhone.put(songs(), 0, 0, true)
            val phone = on(p.phone)
            eventually("told once") { live.puts == 1 }
            delay(1_500)
            assertEquals(1, live.puts)
            p.onPhone.put(p.onPhone.queue, 0, 120_000, true)
            eventually("told of the seek") { live.puts == 2 }
            phone.cancelAndJoin()
            assertEquals(3, live.puts, "and of leaving")
        }

    @Test
    fun aNoteStopsBeingTrueByItself() {
        val note = LiveNote(at = 1_000_000, song = LiveSong("a", "A"), playing = true, position = 10_000, length = 200_000)
        assertEquals(40_000, note.positionAt(1_030_000))
        assertEquals(10_000, note.positionAt(1_400_000), "past its end nothing is known")
        assertEquals(10_000, note.copy(playing = false).positionAt(1_030_000))
        assertTrue(note.soundsAt(1_150_000))
        assertFalse(note.soundsAt(1_000_000 + 3_600_000))
        assertFalse(note.copy(song = null).soundsAt(1_000_000))
    }

    @Test
    fun aLongQueueTravelsInPartAndWithoutItTheSongGoesAlone() {
        assertEquals(0..399, queueWindow(400, 399))
        assertEquals(0..399, queueWindow(2_000, 150))
        assertEquals(400..799, queueWindow(2_000, 555))
        assertEquals(1_800..1_999, queueWindow(2_000, 1_999))

        val note = LiveNote(at = 0, song = LiveSong("v7", "Siete"), place = 3)
        assertEquals(7, note.queueToPlay(songs())!!.second, "the song counts, not the number")
        assertEquals(1, assertNotNull(note.queueToPlay(null)).first.songs.size)
        assertEquals("v7", note.queueToPlay(songs(3))!!.first.songs.single().id)
        assertNull(LiveNote(at = 0).queueToPlay(songs()))
    }

    @Test
    fun aSongThatStartedFromTheTopIsToldApart() {
        val late = StartWatch(61_000)
        assertEquals(StartWatch.Seen.NOT_YET, late.look(false, 61_000), "still loading")
        assertEquals(StartWatch.Seen.NOT_YET, late.look(true, 61_000), "what the player was asked, not where it is")
        assertEquals(StartWatch.Seen.FROM_THE_TOP, late.look(true, 80))

        val fine = StartWatch(61_000)
        val seen = List(40) { fine.look(true, 61_000 + it * 50L) }
        assertEquals(StartWatch.Seen.FINE, seen.last())
        assertTrue(StartWatch.Seen.FROM_THE_TOP !in seen)
        // Only a few seconds in: starting from the top is close enough, and jumping would be heard.
        assertEquals(StartWatch.Seen.NOT_YET, StartWatch(4_000).look(true, 80))
    }

    @Test
    fun aSongKeepsWhatThePlayerNeeds() {
        val song = LiveSong("a", "A", listOf(LiveName("Uno", "c1"), LiveName("Dos")), LiveName("Disco", "b1"), 185, "https://x/y=w544-h544", 544, 544, true, "MUSIC_VIDEO_TYPE_ATV")
        val track = song.toTrack()
        assertEquals("3:05", track.duration)
        assertEquals(song, track.toLiveSong())
        val local = track.copy(thumbnails = track.thumbnails!!.map { it.copy(url = "file:///data/user/0/a.jpg") })
        assertNull(local.toLiveSong().cover)
    }
}
