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
package com.maxrave.kotlinytmusicscraper.extractor

import com.maxrave.kotlinytmusicscraper.YouTube
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** YouTube serves the first megabyte of some links and refuses the rest; no player can open those. */
class PartialLinksTest {
    private val server =
        HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
            createContext("/whole") { it.sendResponseHeaders(206, 2); it.responseBody.write(ByteArray(2)); it.close() }
            createContext("/start") {
                val end = it.requestHeaders.getFirst("Range")?.substringAfter('-')?.toLongOrNull()
                val served = end != null && end <= 1_048_576
                it.sendResponseHeaders(if (served) 206 else 403, if (served) 2 else -1)
                if (served) it.responseBody.write(ByteArray(2))
                it.close()
            }
            start()
        }

    private fun link(path: String, client: String) = "http://127.0.0.1:${server.address.port}/$path?c=$client"

    @AfterTest
    fun stop() = server.stop(0)

    @Test
    fun aLinkServedOnlyAtItsStartIsRefused() =
        runBlocking {
            assertTrue(YouTube().is403Url(link("start", "WEB_REMIX")))
            assertFalse(YouTube().is403Url(link("whole", "VISIONOS")))
        }

    @Test
    fun anAnswerWithOnlySuchLinksIsNotTaken() {
        assertFalse(listOf(251 to link("start", "WEB_REMIX")).headCheckRandomStream())
        assertTrue(listOf(251 to link("start", "WEB_REMIX"), 251 to link("whole", "VISIONOS")).headCheckRandomStream())
    }
}
