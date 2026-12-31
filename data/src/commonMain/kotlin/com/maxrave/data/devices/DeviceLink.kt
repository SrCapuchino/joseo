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

import com.maxrave.data.librarysync.newSyncId
import com.maxrave.data.librarysync.nowMillis
import com.maxrave.domain.repository.DeviceAnswer
import com.maxrave.logger.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.simpmusic.loginsync.MailSlot
import org.simpmusic.loginsync.Mailbox
import kotlin.concurrent.Volatile
import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val TAG = "Devices"

/** The player here, as another device sees it. */
internal interface DevicePlayer {
    /** Something the others are told has changed. */
    val changes: Flow<Any?>
    val inRoom: Boolean

    /** Null with nothing loaded. */
    suspend fun now(): Playing?

    suspend fun queue(): LiveQueue?

    suspend fun play(
        queue: LiveQueue,
        place: Int,
        position: Long,
        playing: Boolean,
    ): Boolean

    suspend fun order(kind: OrderKind)

    data class Playing(
        val song: LiveSong,
        val playing: Boolean,
        val position: Long,
        val length: Long,
    )
}

/**
 * The conversation with one paired device. [live] carries the notes, [queues] the queues; this device
 * writes in [mine] and reads [theirs]. It says nothing by itself unless the music here changes.
 */
internal class DeviceLink(
    private val live: Mailbox,
    private val queues: Mailbox,
    private val mine: MailSlot,
    private val theirs: MailSlot,
    private val player: DevicePlayer,
    /** Whether music can be started here: a phone in a pocket and silent is not allowed to. */
    private val canStart: () -> Boolean = { true },
    private val settle: Duration = 500.milliseconds,
    private val patience: Duration = 9.seconds,
    private val checkEvery: Duration = 5.seconds,
) {
    private val _other = MutableStateFlow<LiveNote?>(null)
    val other: StateFlow<LiveNote?> = _other.asStateFlow()

    /** Whether it answered the last time it was asked; null while nobody has asked. */
    private val _answers = MutableStateFlow<Boolean?>(null)
    val answers: StateFlow<Boolean?> = _answers.asStateFlow()

    private val writing = Mutex()
    private val asking = Mutex()
    private val news = Channel<Unit>(Channel.CONFLATED)

    @Volatile
    private var order: LiveOrder? = null

    @Volatile
    private var handled: String? = null

    @Volatile
    private var answer: DeviceAnswer? = null

    @Volatile
    private var heardAt = 0L

    private var sentQueue: String? = null
    @Volatile
    private var told: LiveNote? = null


    /** When this device last sounded, for whoever compares it with the other one. */
    val lastHeard: Long get() = heardAt

    fun serverNow(): Long = nowMillis() + live.clockAhead

    /** Goes on until cancelled; then the other device is told that this one is no longer there. */
    suspend fun run() =
        try {
            rememberMyself()
            coroutineScope {
                launch { listen() }
                launch { player.changes.collectLatest { news.trySend(Unit) } }
                launch { noticeJumps() }
                launch {
                    other.first { it?.open == true }
                    if (answers.value == null) ask(OrderKind.PING, HELLO)
                }
                launch {
                    for (word in news) {
                        delay(settle)
                        trying("told") { tell() }
                    }
                }
                news.trySend(Unit)
            }
        } finally {
            withContext(NonCancellable) { withTimeoutOrNull(FAREWELL) { trying("said goodbye") { tell(open = false) } } }
        }

    /** What this device said last time: when it last sounded, and which queue is still there. */
    private suspend fun rememberMyself() =
        trying("read its own note") {
            val note = live.get(mine)?.toNote() ?: return@trying
            heardAt = maxOf(heardAt, note.heardAt)
            handled = note.done
            if (queues.get(mine) != null) sentQueue = note.queue
        }

    private suspend fun listen() {
        var wait = FIRST_RETRY
        while (true) {
            // What is there on arrival may be days old; whatever comes after is being said now.
            var arrived = false
            try {
                live.watch(theirs).collect { message ->
                    wait = FIRST_RETRY
                    val note = message?.toNote()
                    _other.value = note
                    if (note?.open == false) _answers.value = false
                    if (note?.open == true && arrived) _answers.value = true
                    arrived = true
                    if (note != null) obey(note)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Logger.w(TAG, "connection lost, back in $wait: ${e.message}")
            }
            delay(wait)
            wait = (wait * 2).coerceAtMost(LAST_RETRY)
        }
    }

    private suspend fun obey(note: LiveNote) {
        val order = note.order ?: return
        if (order.id == handled || abs(serverNow() - order.at) > ORDER_LIVES_MS) return
        handled = order.id
        val kind = OrderKind.entries.firstOrNull { it.name == order.kind }
        answer =
            try {
                when {
                    kind == null -> DeviceAnswer.FAILED
                    kind == OrderKind.PING -> DeviceAnswer.DONE
                    player.inRoom -> DeviceAnswer.IN_A_ROOM
                    (kind == OrderKind.TAKE || kind == OrderKind.PLAY) && !canStart() -> DeviceAnswer.NO_ANSWER
                    kind == OrderKind.TAKE -> take(note)
                    else -> DeviceAnswer.DONE.also { player.order(kind) }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Logger.e(TAG, "order $kind failed", e)
                DeviceAnswer.FAILED
            }
        if (kind != OrderKind.PING) Logger.i(TAG, "$kind from another device: $answer")
        _answers.value = true
        trying("answered") { tell() }
    }

    /** Puts on here what the other device has on, where it is by now. */
    private suspend fun take(note: LiveNote): DeviceAnswer {
        if (note.song == null) return DeviceAnswer.NOTHING_TO_PLAY
        val sent =
            queues.get(theirs)?.let { runCatching { deviceJson.decodeFromString(LiveQueue.serializer(), it.decodeToString()) }.getOrNull() }
        val (queue, place) = note.queueToPlay(sent) ?: return DeviceAnswer.NOTHING_TO_PLAY
        return if (player.play(queue, place, note.positionAt(serverNow()), playing = true)) DeviceAnswer.DONE else DeviceAnswer.FAILED
    }

    suspend fun bringHere(): DeviceAnswer {
        val note = _other.value ?: return DeviceAnswer.NO_ANSWER
        if (player.inRoom || note.room) return DeviceAnswer.IN_A_ROOM
        return try {
            coroutineScope {
                // At the same time: neither has to wait for the other to be done.
                if (note.soundsAt(serverNow())) launch { ask(OrderKind.PAUSE) }
                take(note)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Logger.e(TAG, "music not brought here", e)
            DeviceAnswer.NO_ANSWER
        }
    }

    suspend fun sendThere(): DeviceAnswer {
        if (player.inRoom) return DeviceAnswer.IN_A_ROOM
        if (player.now() == null) return DeviceAnswer.NOTHING_TO_PLAY
        // The note that asks carries where the song is, and its queue goes ahead of it.
        val answer = ask(OrderKind.TAKE)
        if (answer == DeviceAnswer.DONE) player.order(OrderKind.PAUSE)
        return answer
    }

    /** Asks and waits for the other device to say it is done. */
    suspend fun ask(
        kind: OrderKind,
        wait: Duration = patience,
    ): DeviceAnswer =
        asking.withLock {
            val asked = LiveOrder(newSyncId(), kind.name, serverNow())
            order = asked
            val note =
                try {
                    withTimeoutOrNull(wait) {
                        tell()
                        _other.first { it?.done == asked.id }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    Logger.w(TAG, "$kind not sent: ${e.message}")
                    null
                } finally {
                    order = null
                }
            _answers.value = note != null
            // Nobody took it: it is withdrawn, or opening Joseo there in a moment would carry it out.
            if (note == null) withTimeoutOrNull(FAREWELL) { trying("withdrew $kind") { tell() } }
            if (note == null) DeviceAnswer.NO_ANSWER else DeviceAnswer.entries.firstOrNull { it.name == note.answer } ?: DeviceAnswer.DONE
        }

    private suspend fun tell(open: Boolean = true) =
        writing.withLock {
            val playing = player.now()
            val queue = if (playing == null) null else player.queue()
            if (queue != null && queue.key != sentQueue) {
                queues.put(mine, deviceJson.encodeToString(LiveQueue.serializer(), queue).encodeToByteArray())
                sentQueue = queue.key
            }
            val now = serverNow()
            if (playing?.playing == true) heardAt = now
            val note =
                LiveNote(
                    at = now,
                    open = open && canStart(),
                    room = player.inRoom,
                    song = playing?.song,
                    playing = playing?.playing == true,
                    position = playing?.position ?: 0,
                    length = playing?.length ?: 0,
                    queue = queue?.key,
                    place = queue?.songs?.indexOfFirst { it.id == playing?.song?.id }?.coerceAtLeast(0) ?: 0,
                    heardAt = heardAt,
                    order = order,
                    done = handled,
                    answer = answer?.name,
                )
            // Nothing the other one does not already know.
            if (told?.let { it.copy(at = 0, position = 0, heardAt = 0) == note.copy(at = 0, position = 0, heardAt = 0) && !it.leftBy(note) } == true) {
                return@withLock
            }
            live.put(mine, deviceJson.encodeToString(LiveNote.serializer(), note).encodeToByteArray())
            told = note
        }

    /** A seek, or a song that stopped to load: the place told no longer leads to the place it is at. */
    private fun LiveNote.leftBy(note: LiveNote): Boolean {
        val expected = if (playing) position + (note.at - at) else position
        return abs(expected - note.position) > JUMP_MS
    }

    private suspend fun noticeJumps() {
        while (true) {
            delay(checkEvery)
            if (told?.playing == true) news.trySend(Unit)
        }
    }

    private suspend fun trying(
        what: String,
        block: suspend () -> Unit,
    ) {
        try {
            block()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Logger.w(TAG, "not $what: ${e.message}")
        }
    }

    private fun ByteArray.toNote(): LiveNote? = runCatching { deviceJson.decodeFromString(LiveNote.serializer(), decodeToString()) }.getOrNull()

    private companion object {
        val FIRST_RETRY = 3.seconds
        val LAST_RETRY = 2.minutes
        val FAREWELL = 5.seconds
        val HELLO = 6.seconds
        const val ORDER_LIVES_MS = 25_000L
        const val JUMP_MS = 3_000L
    }
}
