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
package com.maxrave.simpmusic.appupdate

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Added for Joseo.
class AppUpdaterTest {
    private fun answer(
        tag: String = "b200",
        url: String = "https://github.com/SrCapuchino/joseo/releases/download/b200/joseo.apk",
        digest: String = "\"sha256:AB12\"",
    ) = """{"tag_name":"$tag","name":"Joseo","body":"- Una\r\n- Dos\n","draft":false,"assets":[
        {"name":"notes.txt","browser_download_url":"x","size":1},
        {"name":"joseo.apk","browser_download_url":"$url","size":29000000,"digest":$digest}]}"""

    @Test
    fun readsANewerRelease() {
        val release = newerRelease(answer(), installed = 199)
        assertEquals(AppRelease(200, "Joseo", "- Una\n- Dos", "https://github.com/SrCapuchino/joseo/releases/download/b200/joseo.apk", 29_000_000, "ab12"), release)
    }

    @Test
    fun theSameOrAnOlderOneIsNoUpdate() {
        assertNull(newerRelease(answer(), installed = 200))
        assertNull(newerRelease(answer(), installed = 300))
    }

    @Test
    fun aComputerTakesItsOwnInstallerOrNothing() {
        assertNull(newerRelease(answer(), installed = 199, kind = ".msi"))
        val both =
            answer().replace(
                "\"assets\":[",
                "\"assets\":[{\"name\":\"joseo.msi\",\"browser_download_url\":\"https://github.com/SrCapuchino/joseo/releases/download/b200/joseo.msi\"," +
                    "\"size\":7,\"digest\":\"sha256:CD\"},",
            )
        assertEquals("cd", newerRelease(both, installed = 199, kind = ".msi")?.sha256)
        assertEquals("ab12", newerRelease(both, installed = 199)?.sha256)
    }

    @Test
    fun nothingItCannotVouchForIsTaken() {
        assertNull(newerRelease(answer(digest = "null"), installed = 1))
        assertNull(newerRelease(answer(url = "https://github.com/otro/joseo/releases/download/b200/joseo.apk"), installed = 1))
        assertNull(newerRelease(answer(tag = "v3"), installed = 1))
        assertNull(newerRelease("""{"message":"Not Found"}""", installed = 1))
        assertNull(newerRelease("<html>", installed = 1))
    }
}
