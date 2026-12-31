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

package org.simpmusic.loginsync

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.timeout
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.fromHttpToGmtDate
import io.ktor.http.isSuccess
import io.ktor.util.date.GMTDate
import io.ktor.utils.io.readUTF8Line
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlin.concurrent.Volatile
import kotlin.io.encoding.Base64
import kotlin.math.abs

// Added for Joseo.

enum class MailSlot(
    internal val path: String,
) {
    /** Written by the phone, read by the computer. */
    REQUEST("q"),

    /** Written by the computer, read by the phone. */
    ANSWER("r"),
}

/** A place on the internet with one message in each direction, for two paired devices that cannot meet. */
interface Mailbox {
    suspend fun put(
        slot: MailSlot,
        plain: ByteArray,
    )

    /** Null when it is empty, or holds something this pairing did not write. */
    suspend fun get(slot: MailSlot): ByteArray?

    suspend fun remove(slot: MailSlot)

    /** What is there now and every time it changes. Fails when the connection does. */
    fun watch(slot: MailSlot): Flow<ByteArray?>

    /** How far ahead of this device's clock the mailbox's is, in ms. Two devices compare times on the latter. */
    val clockAhead: Long get() = 0
}

/**
 * [Mailbox] over the REST interface of a Firebase Realtime Database. Everything is sealed with the pairing
 * key before it leaves, as on the home network, and kept under [id], which nobody can guess or list.
 */
class PairedMailbox(
    url: String,
    id: String,
    private val key: ByteArray,
    private val phoneId: String,
) : Mailbox {
    override val clockAhead: Long get() = ahead

    private val base = "${url.substringBefore('?').trimEnd('/')}/m/$id"

    /** Only Firebase's emulator needs one, to know which database is meant. */
    private val query = url.substringAfter('?', "")

    override suspend fun put(
        slot: MailSlot,
        plain: ByteArray,
    ) {
        // Base64's web alphabet has nothing JSON would escape.
        val body = "\"" + Base64.UrlSafe.encode(LoginSyncCipher.seal(key, aad(slot), PairedSyncWire.gzip(plain))) + "\""
        if (body.length > MAX_CHARS) throw PairedSyncException(PairedSyncException.Kind.FAILED, "message too large for the mailbox")
        reaching {
            http
                .put(urlOf(slot, "print=silent")) {
                    contentType(ContentType.Application.Json)
                    setBody(body)
                }.checked()
        }
    }

    override suspend fun get(slot: MailSlot): ByteArray? = open(slot, reaching { http.get(urlOf(slot)).checked().bodyAsText() })

    override suspend fun remove(slot: MailSlot) {
        reaching { http.delete(urlOf(slot, "print=silent")).checked() }
    }

    override fun watch(slot: MailSlot): Flow<ByteArray?> =
        flow {
            http
                .prepareGet(urlOf(slot)) {
                    header(HttpHeaders.Accept, "text/event-stream")
                    timeout {
                        requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                        // It says it is alive every 30 s: longer without a word is a dead connection.
                        socketTimeoutMillis = 90_000
                    }
                }.execute { response ->
                    response.checked()
                    val lines = response.bodyAsChannel()
                    var event = ""
                    while (true) {
                        val line = lines.readUTF8Line(MAX_CHARS + 1_000) ?: break
                        when {
                            line.startsWith("event:") -> event = line.substringAfter(':').trim()
                            line.startsWith("data:") && event == "put" -> {
                                val data = PairedSyncWire.json.parseToJsonElement(line.substringAfter(':').trim()).jsonObject["data"]
                                emit(if (data == null || data is JsonNull) null else open(slot, data.toString()))
                            }
                            line.startsWith("data:") && (event == "cancel" || event == "auth_revoked") -> break
                        }
                    }
                }
            throw PairedSyncException(PairedSyncException.Kind.UNREACHABLE, "the mailbox closed the connection")
        }

    /** No connection is not a failure to explain with its technical name: the mailbox is out of reach. */
    private suspend fun <T> reaching(call: suspend () -> T): T =
        try {
            call()
        } catch (e: Exception) {
            if (e is CancellationException || e is PairedSyncException) throw e
            throw PairedSyncException(PairedSyncException.Kind.UNREACHABLE, e.describe())
        }

    private fun open(
        slot: MailSlot,
        json: String,
    ): ByteArray? {
        val text = (PairedSyncWire.json.parseToJsonElement(json) as? JsonPrimitive)?.contentOrNull ?: return null
        val sealed = runCatching { Base64.UrlSafe.decode(text) }.getOrNull() ?: return null
        return LoginSyncCipher.open(key, aad(slot), sealed)?.let(PairedSyncWire::gunzip)
    }

    private fun aad(slot: MailSlot) = PairedSyncWire.aad("mailbox", reply = slot == MailSlot.ANSWER, phoneId = phoneId)

    private fun urlOf(
        slot: MailSlot,
        option: String = "",
    ) = "$base/${slot.path}.json" + listOf(option, query).filter { it.isNotEmpty() }.joinToString("&").let { if (it.isEmpty()) "" else "?$it" }

    private fun HttpResponse.checked(): HttpResponse {
        headers[HttpHeaders.Date]?.let { runCatching { it.fromHttpToGmtDate().timestamp }.getOrNull() }?.let { date ->
            // It comes in whole seconds and some time later, so a small difference is no difference.
            val apart = date + 500 - GMTDate().timestamp
            ahead = if (abs(apart) > 2_000) apart else 0
        }
        if (!status.isSuccess()) throw PairedSyncException(PairedSyncException.Kind.UNREACHABLE, "mailbox: HTTP ${status.value}")
        return this
    }

    private companion object {
        /** Firebase takes strings of up to 10 MB. */
        const val MAX_CHARS = 9_000_000

        @Volatile
        var ahead = 0L

        val http by lazy {
            HttpClient(syncHttpEngine()) {
                expectSuccess = false
                install(HttpTimeout) {
                    connectTimeoutMillis = 10_000
                    requestTimeoutMillis = 60_000
                }
            }
        }
    }
}
