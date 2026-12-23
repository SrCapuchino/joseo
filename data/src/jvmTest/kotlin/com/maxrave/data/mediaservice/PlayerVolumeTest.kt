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

package com.maxrave.data.mediaservice

import com.maxrave.domain.manager.DataStoreManager
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import java.lang.reflect.Proxy
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerVolumeTest {
    private var saved = 0.0638f
    private val texts = HashMap<String, String>()
    private val settings =
        Proxy.newProxyInstance(javaClass.classLoader, arrayOf(DataStoreManager::class.java)) { _, method, args ->
            when (method.name) {
                "getPlayerVolume" -> flowOf(saved)
                "setPlayerVolume" -> saved = args[0] as Float
                "getString" -> flowOf(texts[args[0]])
                "putString" -> texts[args[0] as String] = args[1] as String
                else -> error(method.name)
            }
        } as DataStoreManager

    @Test
    fun `a saved level moves along the bar once and sounds the same`() =
        runBlocking {
            val bar = settings.playerVolumeOnBar(windows = true)
            assertEquals(0.4f, bar, 0.005f)
            assertEquals(0.0638f, bar.pow(3), 0.0001f)
            assertEquals(bar, settings.playerVolumeOnBar(windows = true))
        }

    @Test
    fun `other systems keep theirs, and silence and full stay put`() =
        runBlocking {
            assertEquals(0.0638f, settings.playerVolumeOnBar(windows = false))
            assertEquals(0f, onNaturalScale(0f))
            assertEquals(1f, onNaturalScale(1f))
        }
}
