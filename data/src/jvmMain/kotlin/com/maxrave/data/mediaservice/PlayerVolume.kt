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
import kotlinx.coroutines.flow.first
import kotlin.math.cbrt

private const val KEY = "joseo_natural_volume"

/**
 * The saved volume, on the bar's scale. On Windows that scale became cubic (`OwnVolume` in media-jvm), so
 * a level saved before moves along the bar once, to where it sounds the same.
 */
internal suspend fun DataStoreManager.playerVolumeOnBar(windows: Boolean = System.getProperty("os.name").startsWith("Windows")): Float {
    val saved = playerVolume.first()
    if (!windows || getString(KEY).first() == DataStoreManager.TRUE) return saved
    val moved = onNaturalScale(saved)
    setPlayerVolume(moved)
    putString(KEY, DataStoreManager.TRUE)
    return moved
}

internal fun onNaturalScale(linear: Float): Float = cbrt(linear.coerceIn(0f, 1f))
