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

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds

class PairingMailboxTest {
    private class MemoryMailbox : Mailbox {
        val slots = MailSlot.entries.associateWith { MutableStateFlow<ByteArray?>(null) }

        override suspend fun put(
            slot: MailSlot,
            plain: ByteArray,
        ) {
            slots.getValue(slot).value = plain
        }

        override suspend fun get(slot: MailSlot) = slots.getValue(slot).value

        override suspend fun remove(slot: MailSlot) {
            slots.getValue(slot).value = null
        }

        override fun watch(slot: MailSlot): Flow<ByteArray?> = slots.getValue(slot)
    }

    private val phone = PhoneHello("phone-1", "Nothing A142", "Android 17")

    /** JOSEO_MAILBOX runs it through a real database, the emulator's. */
    private fun ends(): Pair<PairingMailbox, PairingMailbox> {
        val key = newPairingKey()
        val invite = checkNotNull(SyncPairInvite.parse(SyncPairInvite(listOf("10.0.0.1"), 1, key).toUri()))
        System.getenv("JOSEO_MAILBOX")?.let { return PairingMailbox(it, invite) to PairingMailbox(it, key) }
        val box = MemoryMailbox()
        return PairingMailbox(box, 20.milliseconds, 400.milliseconds) to PairingMailbox(box, 20.milliseconds)
    }

    @Test
    fun aPhoneOnAnotherNetworkPairs() =
        runBlocking {
            val (mobile, computer) = ends()
            var paired: PhoneHello? = null
            val serving =
                launch(Dispatchers.Default) {
                    computer.serve({ DesktopHello("pc", "Mi PC", "Windows") }) {
                        paired = it
                        PairGrant("pc", "Mi PC", "Windows", "ab".repeat(32), PairedSyncWire.PORT, listOf("192.168.1.5"))
                    }
                }
            assertEquals("Mi PC", mobile.hello(phone).name)
            assertNull(paired, "asking who it is does not pair")
            assertEquals("ab".repeat(32), mobile.pair(phone).keyHex)
            assertEquals(phone, paired)
            serving.cancel()
        }

    @Test
    fun aCodeNobodyShowsIsNotAnswered() =
        runBlocking {
            if (System.getenv("JOSEO_MAILBOX") != null) return@runBlocking
            val e = assertFailsWith<PairedSyncException> { ends().first.hello(phone) }
            assertEquals(PairedSyncException.Kind.UNREACHABLE, e.kind)
        }
}
