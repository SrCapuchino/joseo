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

package org.simpmusic.loginsync

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import okio.ByteString.Companion.toByteString
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/*
 * Pairing when the phone cannot reach the computer: another network, a router that keeps its devices apart,
 * a firewall. The very same hello and grant, left in the mailbox under an address only the QR gives and
 * sealed with the QR's one-time key. Whoever has not seen the code can neither find them nor read them.
 */

@Serializable
private data class PairLetter(
    val nonce: String,
    val kind: String,
    val phone: PhoneHello,
)

@Serializable
private data class PairAnswer(
    val nonce: String,
    val hello: DesktopHello? = null,
    val grant: PairGrant? = null,
)

/** The mailbox of one pairing code. */
class PairingMailbox(
    private val box: Mailbox,
    private val lookEvery: Duration = 700.milliseconds,
    private val patience: Duration = 15.seconds,
) {
    constructor(url: String, oneTimeKey: ByteArray) : this(
        PairedMailbox(url, ("joseo-pairing-v1|".encodeToByteArray() + oneTimeKey).toByteString().sha256().hex(), oneTimeKey, ""),
    )

    constructor(url: String, invite: SyncPairInvite) : this(url, invite.key)

    /** The phone: who shows the code. */
    suspend fun hello(phone: PhoneHello): DesktopHello = ask(PairedSyncWire.PAIR_HELLO, phone).hello ?: throw noAnswer()

    /** The phone: the key it uses from now on. */
    suspend fun pair(phone: PhoneHello): PairGrant {
        val grant = ask(PairedSyncWire.PAIR, phone).grant ?: throw noAnswer()
        box.remove(MailSlot.ANSWER)
        return grant
    }

    private suspend fun ask(
        kind: String,
        phone: PhoneHello,
    ): PairAnswer {
        val nonce = PairedSyncWire.nonce()
        box.put(MailSlot.REQUEST, PairedSyncWire.json.encodeToString(PairLetter.serializer(), PairLetter(nonce, kind, phone)).encodeToByteArray())
        return withTimeoutOrNull(patience) {
            while (true) {
                val answer =
                    box.get(MailSlot.ANSWER)?.let {
                        runCatching { PairedSyncWire.json.decodeFromString(PairAnswer.serializer(), it.decodeToString()) }.getOrNull()
                    }
                if (answer?.nonce == nonce) return@withTimeoutOrNull answer
                delay(lookEvery)
            }
            @Suppress("UNREACHABLE_CODE")
            null
        } ?: throw noAnswer()
    }

    private fun noAnswer() = PairedSyncException(PairedSyncException.Kind.UNREACHABLE, "nobody answered this code")

    /** The computer, while it shows the code: answers until a phone is paired. */
    suspend fun serve(
        hello: suspend () -> DesktopHello,
        grant: suspend (PhoneHello) -> PairGrant,
    ) {
        box
            .watch(MailSlot.REQUEST)
            .firstOrNull { message ->
                val letter =
                    message?.let { runCatching { PairedSyncWire.json.decodeFromString(PairLetter.serializer(), it.decodeToString()) }.getOrNull() }
                        ?: return@firstOrNull false
                val paired = letter.kind == PairedSyncWire.PAIR
                val answer = if (paired) PairAnswer(letter.nonce, grant = grant(letter.phone)) else PairAnswer(letter.nonce, hello = hello())
                box.put(MailSlot.ANSWER, PairedSyncWire.json.encodeToString(PairAnswer.serializer(), answer).encodeToByteArray())
                paired
            }
        box.remove(MailSlot.REQUEST)
        // The phone takes the grant and clears it away; one that never came back leaves nothing behind either.
        delay(GRANT_WAITS)
        box.remove(MailSlot.ANSWER)
    }

    private companion object {
        val GRANT_WAITS = 1.minutes
    }
}
