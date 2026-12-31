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

import com.maxrave.data.db.SyncDao
import com.maxrave.logger.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import okio.ByteString.Companion.encodeUtf8
import org.simpmusic.loginsync.MailSlot
import org.simpmusic.loginsync.Mailbox
import org.simpmusic.loginsync.PairedMailbox
import org.simpmusic.loginsync.keyFromHex
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

// Added for Joseo.

/*
 * Library sync when the phone and the computer are not on the same network, or not on at the same time.
 * Both leave sealed messages in a mailbox on the internet: the phone its request, the computer its answer.
 * They are the very same request and reply they exchange face to face, so the merging does not know the
 * difference, and the mailbox sees neither what they say nor whose they are. The phone always leaves a
 * request behind, even an empty one, so the computer has somewhere to put what changes there later.
 */

internal object SyncCloud {
    /** The Firebase Realtime Database the messages wait in; see `nube/`. Empty: only the home network.
     * No secret: what is in it is sealed, and its rules let nobody look around. */
    const val URL = "https://joseo-buzon-25c8-default-rtdb.europe-west1.firebasedatabase.app"
}

/** The request waiting in the mailbox: what is needed to take its answer after the app was closed. */
@Serializable
internal data class StandingRequest(
    val nonce: String,
    val since: Long,
    val signature: String,
)

/** What either side leaves instead of a request or an answer when the pairing is over. */
@Serializable
private data class Goodbye(
    val goodbye: Boolean = false,
)

/** The mailbox of one pairing. Its address comes out of the pairing key, so only the two of them can find it. */
internal fun mailboxFor(
    url: String,
    keyHex: String,
    phoneId: String,
    /** Each use has an address of its own: the library, what is playing, the queues. */
    purpose: String = "joseo-mailbox-v1",
): Mailbox? {
    if (url.isEmpty()) return null
    val key = keyHex.keyFromHex() ?: return null
    return PairedMailbox(url, "$purpose|$keyHex".encodeUtf8().sha256().hex(), key, phoneId)
}

internal suspend fun Mailbox.leaveGoodbye(slot: MailSlot) = put(slot, syncJson.encodeToString(Goodbye.serializer(), Goodbye(true)).encodeToByteArray())

private fun ByteArray.isGoodbye(): Boolean = runCatching { syncJson.decodeFromString(Goodbye.serializer(), decodeToString()).goodbye }.getOrDefault(false)

/** The phone's side. */
internal class MailboxPhone(
    private val engine: SyncEngine,
    private val prefs: SyncPrefs,
    private val waitForAnswer: Duration = 12.seconds,
    private val lookEvery: Duration = 1500.milliseconds,
) {
    enum class Outcome {
        /** The computer had answered, now or since the last time. */
        SYNCED,

        /** Everything here is in the mailbox; the computer has yet to take it. */
        LEFT,

        /** Nothing here the computer does not have, and nothing from it. */
        NOTHING_NEW,

        /** The computer removed this phone. */
        GONE,
    }

    suspend fun round(
        box: Mailbox,
        desktopName: String,
        backup: suspend () -> Unit,
    ): Outcome {
        var synced = false
        repeat(MAX_BATCHES) {
            val standing = prefs.current().standing
            val answer = box.get(MailSlot.ANSWER)
            if (answer?.isGoodbye() == true) return Outcome.GONE
            val reply = answer?.let { syncJson.decodeFromString(SyncResponse.serializer(), it.decodeToString()) }
            var more = false
            if (reply != null && reply.nonce == standing?.nonce) {
                more = engine.applyReply(SyncRequest(prefs.deviceId(), standing.nonce, standing.since), reply, desktopName, backup)
                prefs.update { it.copy(standing = null) }
                box.remove(MailSlot.ANSWER)
                synced = true
            }
            val request = leave(box)
            val waiting = request.changes.isNotEmpty() || request.covers.isNotEmpty()
            if (!waiting && !more) return if (synced) Outcome.SYNCED else Outcome.NOTHING_NEW
            val nonce = prefs.current().standing?.nonce
            val answered =
                withTimeoutOrNull(waitForAnswer) {
                    while (box.get(MailSlot.ANSWER)?.let { it.isGoodbye() || nonceOf(it) == nonce } != true) delay(lookEvery)
                } != null
            if (!answered) return if (waiting) Outcome.LEFT else Outcome.SYNCED
        }
        return Outcome.SYNCED
    }

    /** After a round face to face: what waits in the mailbox is old news, so a new request takes its place. */
    suspend fun refresh(box: Mailbox) {
        if (prefs.current().standing?.since == prefs.current().lastServerSeq) return
        prefs.update { it.copy(standing = null) }
        box.remove(MailSlot.ANSWER)
        leave(box)
    }

    private suspend fun leave(box: Mailbox): SyncRequest {
        val request = engine.nextRequest()
        val signature =
            (listOf(request.since.toString()) + request.changes.map { it.id } + request.covers.map { it.name } + "|" + request.wantCovers)
                .joinToString(",")
                .encodeUtf8()
                .sha256()
                .hex()
        if (prefs.current().standing?.signature == signature) return request
        box.put(MailSlot.REQUEST, syncJson.encodeToString(SyncRequest.serializer(), request).encodeToByteArray())
        prefs.update { it.copy(standing = StandingRequest(request.nonce, request.since, signature)) }
        return request
    }

    private fun nonceOf(answer: ByteArray): String? =
        runCatching { syncJson.decodeFromString(SyncResponse.serializer(), answer.decodeToString()).nonce }.getOrNull()

    private companion object {
        const val MAX_BATCHES = 50
    }
}

/** The computer's side, for one phone: answers what it asks, and answers again when something changes here. */
internal class MailboxHost(
    private val dao: SyncDao,
    private val lookEvery: Duration = 5.seconds,
    private val settle: Duration = 3.seconds,
) {
    private val asked = mutableSetOf<String>()

    /** Goes on until cancelled, through whatever happens to the connection. */
    suspend fun serve(
        box: Mailbox,
        merge: suspend (SyncRequest) -> SyncResponse,
        onGoodbye: suspend () -> Unit,
    ) {
        var wait = FIRST_RETRY
        while (true) {
            try {
                box.watch(MailSlot.REQUEST).collectLatest { message ->
                    wait = FIRST_RETRY
                    when {
                        message == null -> Unit
                        message.isGoodbye() -> onGoodbye()
                        else -> answer(box, syncJson.decodeFromString(SyncRequest.serializer(), message.decodeToString()), merge)
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Logger.w(TAG, "mailbox lost, back in $wait: ${e.message}")
            }
            delay(wait)
            wait = (wait * 2).coerceAtMost(LAST_RETRY)
        }
    }

    private suspend fun answer(
        box: Mailbox,
        request: SyncRequest,
        merge: suspend (SyncRequest) -> SyncResponse,
    ) {
        var seen = -1L
        var said: Set<String>? = null
        val resend = mutableSetOf<String>()
        while (true) {
            if (dao.maxSeq() != seen) {
                // A run of changes here goes out as one.
                if (seen >= 0) delay(settle)
                // Not cut halfway when the phone leaves another request meanwhile.
                withContext(NonCancellable) {
                    val reply = merge(request)
                    seen = dao.maxSeq()
                    resend += reply.resend
                    val news = (reply.acked + reply.changes.map { it.id } + reply.covers.map { it.name } + (reply.wantCovers - asked)).toSet()
                    if (news.isNotEmpty() && news != said) {
                        box.put(MailSlot.ANSWER, syncJson.encodeToString(SyncResponse.serializer(), reply.copy(resend = resend.toList())).encodeToByteArray())
                        said = news
                        asked += reply.wantCovers
                        Logger.i(TAG, "answered in the mailbox: ${reply.changes.size} changes, ${reply.covers.size} covers")
                    }
                }
            }
            delay(lookEvery)
        }
    }

    private companion object {
        const val TAG = "LibrarySync"
        val FIRST_RETRY = 5.seconds
        val LAST_RETRY = 5.minutes
    }
}
