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
package com.maxrave.kotlinytmusicscraper.extractor

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.measureTime

// Added for Joseo
class SongLinksTest {
    private val asked = CopyOnWriteArrayList<LinkWay>()
    private val good = listOf(251 to "https://example.com/a")

    private fun links(
        signedIn: Boolean = true,
        answer: suspend (LinkWay, Int) -> LinkAttempt,
    ) = SongLinks(CoroutineScope(SupervisorJob() + Dispatchers.IO), overlapAfterMs = 200, signedIn = { signedIn }) { _, way ->
        asked += way
        answer(way, asked.count { it == way })
    }

    private fun found() = LinkAttempt.Found(good, "test")

    @Test
    fun aFirstTryThatWorksAsksNobodyElse() =
        runBlocking {
            assertEquals(good, links { _, _ -> found() }.find("a"))
            assertEquals(listOf(LinkWay.LOCAL), asked.toList())
        }

    @Test
    fun aHangingTryDoesNotHoldTheSong() =
        runBlocking {
            val links = links { way, _ -> if (way == LinkWay.LOCAL) delay(5_000).let { found() } else found() }
            val took = measureTime { assertEquals(good, links.find("a")) }
            assertTrue(took.inWholeMilliseconds in 150..1_500, "$took")
        }

    @Test
    fun aRefusalIsAskedAgainTheQuickWay() =
        runBlocking {
            val links = links { way, n -> if (way == LinkWay.LOCAL && n == 2) found() else LinkAttempt.Refused }
            assertEquals(good, links.find("a"))
            assertEquals(2, asked.count { it == LinkWay.LOCAL })
            assertTrue(LinkWay.REMOTE !in asked && LinkWay.STOCK !in asked)
        }

    @Test
    fun brokenLinksAreDecipheredElsewhere() =
        runBlocking {
            assertEquals(good, links { way, _ -> if (way == LinkWay.REMOTE) found() else LinkAttempt.Failed }.find("a"))
            assertEquals(1, asked.count { it == LinkWay.LOCAL })
        }

    @Test
    fun everythingFailingEnds() =
        runBlocking {
            assertEquals(emptyList(), links { _, _ -> error("no network") }.find("a"))
            assertEquals(1, asked.count { it == LinkWay.STOCK })
            asked.clear()
            assertEquals(emptyList(), links(signedIn = false) { _, _ -> LinkAttempt.Refused }.find("a"))
            assertTrue(LinkWay.STOCK !in asked)
        }

    @Test
    fun aPreparedSearchIsSharedAndUsedOnce() =
        runBlocking {
            val links = links { _, _ -> delay(80).let { found() } }
            links.prepare("a")
            delay(20)
            listOf(async { links.find("a") }, async { links.find("a") }).forEach { assertEquals(good, it.await()) }
            assertEquals(1, asked.size)
            links.find("a")
            assertEquals(2, asked.size)
        }
}
