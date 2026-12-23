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

package com.simpmusic.media_jvm.mpv

import com.maxrave.domain.manager.DataStoreManager
import com.maxrave.logger.Logger
import com.sun.jna.Platform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.cbrt

/**
 * On Windows the volume bar moves a volume of Joseo's own, inside mpv, and leaves the Windows mixer to
 * the user. mpv's `ao-volume` is Joseo's entry in that mixer: moving it from here fought with the user
 * over it, and it is linear, so nearly all of the bar was too loud. mpv's own `volume` is cubic, which
 * is close to how loud a sound is heard to be.
 */
internal object OwnVolume {
    val active: Boolean = Platform.isWindows()

    private const val TAG = "OwnVolume"
    private const val KEY = "joseo_mixer_given_back"
    private const val SEPARATOR = "\n"

    /** Outputs whose mixer entry an earlier run already gave back. Null until read. */
    @Volatile
    private var givenBack: Set<String>? = null
    private var save: (String) -> Unit = {}
    private val seen = LinkedHashSet<String>()

    /** For mpv's `volume`, which cubes it. The sleep timer's fade was made for a linear one. */
    fun percent(
        master: Int,
        sleep: Int,
        fade: Int,
    ): Double = master * cbrt(sleep / 100.0) * fade / 100.0

    fun start(
        scope: CoroutineScope,
        settings: DataStoreManager,
    ) {
        if (!active) return
        scope.launch(Dispatchers.IO) {
            givenBack = settings.getString(KEY).first().orEmpty().split(SEPARATOR).filterTo(HashSet()) { it.isNotEmpty() }
        }
        save = { output ->
            scope.launch(Dispatchers.IO) {
                val all = settings.getString(KEY).first().orEmpty().split(SEPARATOR).filter { it.isNotEmpty() } + output
                settings.putString(KEY, all.distinct().joinToString(SEPARATOR))
            }
        }
    }

    /**
     * Whether the mixer entry of this output still holds the level older versions left there, which
     * Windows remembers for each one. It goes back to full during the first run that plays through it, for
     * every stream opened meanwhile, and is the user's from then on.
     */
    fun shouldGiveBack(pickedDevice: String?): Boolean {
        val before = givenBack ?: return false
        val output = pickedDevice?.takeIf { it != "auto" } ?: SystemDefaultOutput.read() ?: return false
        if (output in before) return false
        if (synchronized(seen) { seen.add(output) }) {
            Logger.i(TAG, "Mixer entry back to full")
            save(output)
        }
        return true
    }
}
