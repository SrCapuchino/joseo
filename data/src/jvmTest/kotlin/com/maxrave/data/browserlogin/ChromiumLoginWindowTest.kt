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

package com.maxrave.data.browserlogin

import com.maxrave.domain.repository.BrowserLoginTarget
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChromiumLoginWindowTest {
    private val answer =
        """[
        {"name":"SAPISID","value":"a/b","domain":".youtube.com","path":"/","expires":4102444800.5,"httpOnly":false,"secure":true},
        {"name":"SID","value":"g.x","domain":".youtube.com","path":"/","expires":-1,"httpOnly":false,"secure":false},
        {"name":"LOGIN_INFO","value":"v","domain":".youtube.com","path":"/","expires":4102444800,"httpOnly":true,"secure":true},
        {"name":"SID","value":"other","domain":".google.com","path":"/","expires":4102444800,"httpOnly":true,"secure":true},
        {"name":"X","value":"y","domain":"notyoutube.com","path":"/","expires":4102444800,"httpOnly":true,"secure":true}
        ]"""

    @Test
    fun `keeps YouTube's cookies only`() {
        val records = DevTools.parseCookies(Json.parseToJsonElement(answer).jsonArray)
        assertEquals(listOf("SAPISID", "SID", "LOGIN_INFO"), records.map { it.name })
        assertEquals(listOf(4102444800L, 0L, 4102444800L), records.map { it.expiresSeconds })

        val cookies = BrowserCookieRecord.toCookies(records, BrowserLoginTarget.YOUTUBE)
        assertEquals("SAPISID=a/b; SID=g.x; LOGIN_INFO=v", cookies.cookie)
        assertTrue("#HttpOnly_.youtube.com" in cookies.netscapeCookie)
        assertFalse("google.com" in cookies.netscapeCookie)
    }
}
