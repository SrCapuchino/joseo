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

import com.maxrave.common.AudioStep
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class SongLinksTest {
    private fun link(
        itag: Int,
        client: String,
    ) = itag to "https://r1.googlevideo.com/videoplayback?itag=$itag&c=$client"

    private val mixed =
        listOf(link(251, "WEB_REMIX"), link(250, "WEB_REMIX"), link(136, "WEB_REMIX"), link(251, "VISIONOS"), link(140, "VISIONOS"))

    @Test
    fun aRefusedClientGivesWayToTheSameSoundFromAnother() =
        runBlocking {
            val kept = mixed.keepLivingAudio { "WEB_REMIX" in it }!!
            assertEquals(link(251, "VISIONOS"), kept.first { it.first == 251 })
            assertTrue(kept.none { it.first == 250 }, "a sound with no good link must not be chosen")
            assertTrue(link(136, "WEB_REMIX") in kept, "pictures are left alone")
        }

    @Test
    fun anAnswerThatPlaysStaysAsItCame() =
        runBlocking {
            assertEquals(mixed, mixed.keepLivingAudio { false })
        }

    @Test
    fun eachClientIsAskedOnce() =
        runBlocking {
            val asked = mutableListOf<String?>()
            mixed.keepLivingAudio {
                asked += clientOf(it)
                false
            }
            assertEquals(listOf<String?>("WEB_REMIX", "VISIONOS"), asked)
        }

    @Test
    fun noSoundThatPlaysIsNoAnswer() =
        runBlocking {
            assertNull(mixed.keepLivingAudio { true })
            assertNull(listOf(link(136, "VISIONOS")).keepLivingAudio { false })
        }

    @Test
    fun highWithoutPremiumPlaysMedium() {
        assertEquals(listOf(774, 141, 251, 140, 250), AudioStep.nearest(774))
        assertEquals(listOf(141, 774, 251, 140, 250), AudioStep.nearest(141))
        assertEquals(listOf(251, 140, 250, 774, 141), AudioStep.nearest(251))
        assertEquals(listOf(250, 251, 140, 774, 141), AudioStep.nearest(250))
    }

    @Test
    fun whoeverAsksMeanwhileSharesTheAnswer() =
        runBlocking {
            var asked = 0
            val gate = CompletableDeferred<Unit>()
            val lookup = SharedLookup<String, Int>(CoroutineScope(Dispatchers.Default))
            val ask: suspend () -> Int = {
                gate.await()
                ++asked
            }
            val first = async { lookup.get("a", ask) }
            yield()
            val second = async { lookup.get("a", ask) }
            yield()
            // The one who asked first leaves; the other still gets its song.
            first.cancelAndJoin()
            gate.complete(Unit)
            assertEquals(1, second.await())
            assertEquals(2, lookup.get("a", ask), "a later question must ask again")
        }

    @Test
    fun aStuckQuestionIsNotWaitedFor() =
        runBlocking {
            val clock = TestTimeSource()
            val lookup = SharedLookup<String, Int>(CoroutineScope(Dispatchers.Default), clock = clock)
            val stuck = async { lookup.get("a") { CompletableDeferred<Int>().await() } }
            yield()
            clock += 16.seconds
            assertEquals(7, lookup.get("a") { 7 })
            stuck.cancelAndJoin()
        }

    @Test
    fun aFailureReachesWhoAskedAndIsForgotten() =
        runBlocking {
            val lookup = SharedLookup<String, Int>(CoroutineScope(Dispatchers.Default))
            assertTrue(runCatching { lookup.get("a") { error("no") } }.isFailure)
            assertEquals(3, lookup.get("a") { 3 })
        }

    @Test
    fun theWayThatWorksGoesFirstAndIsReconsidered() {
        val clock = TestTimeSource()
        val routes = RouteMemory(clock)
        routes.onlyWorked(SongRoute.BRAVE)
        assertNull(routes.first(), "one song alone decides nothing")
        routes.signedInWorked()
        routes.onlyWorked(SongRoute.BRAVE)
        assertNull(routes.first(), "they have to come in a row")
        routes.onlyWorked(SongRoute.NO_LOGIN)
        assertNull(routes.first(), "and by the same way")
        routes.onlyWorked(SongRoute.NO_LOGIN)
        assertEquals(SongRoute.NO_LOGIN, routes.first())
        routes.noLoginFailed()
        assertNull(routes.first())
    }

    @Test
    fun oneSongRenewsTheWayOnceItsTimeIsUp() {
        val clock = TestTimeSource()
        val routes = RouteMemory(clock)
        repeat(2) { routes.onlyWorked(SongRoute.BRAVE) }
        clock += 31.minutes
        assertNull(routes.first(), "the login gets another chance")
        routes.onlyWorked(SongRoute.BRAVE)
        assertEquals(SongRoute.BRAVE, routes.first())
        clock += 31.minutes
        routes.signedInWorked()
        routes.onlyWorked(SongRoute.BRAVE)
        assertNull(routes.first(), "the login works again")
    }

    @Test
    fun onlyASongYouTubeDoesNotOfferCountsAsSuch() {
        NotOffered.record("alice", "Got error UNPLAYABLE: \"This video is not available\"")
        NotOffered.record("bot", "Got error LOGIN_REQUIRED: \"Sign in to confirm you're not a bot\"")
        NotOffered.record("net", "Unable to resolve host")
        NotOffered.record("none", null)
        assertTrue(NotOffered.has("alice"))
        assertTrue(!NotOffered.has("bot") && !NotOffered.has("net") && !NotOffered.has("none"))
        NotOffered.forget("alice")
        assertTrue(!NotOffered.has("alice"))
    }
}
