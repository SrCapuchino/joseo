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

package com.maxrave.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * A small copy of what took the user years to put together: playlists, likes and who they follow. On
 * Android it is the only file the system keeps in the user's Google account (see the backup rules in the
 * manifest), so it survives losing the phone. It never holds a sign-in, a setting or the history.
 */
interface LibraryCopyRepository {
    /** When this install last saved its copy, in epoch milliseconds; null when it never has. */
    val savedAt: Flow<Long?>

    /**
     * Saves the copy when the last one is older than a few hours, or always with [now]. Does nothing
     * while a copy from another install waits for an answer, since saving would write over it. With
     * automatic backups off it removes the copy instead. True when a copy was written.
     */
    suspend fun save(now: Boolean = false): Boolean

    /** The copy another install left here (a new phone, or the app installed again), or null. */
    suspend fun waiting(): LibraryCopyInfo?

    /** Adds what is in the waiting copy to this library, removing nothing. False when it could not. */
    suspend fun restore(): Boolean

    /** The user wants to start anew: the waiting copy goes. */
    suspend fun discard()
}

data class LibraryCopyInfo(
    val savedAt: Long,
    val playlists: Int,
    val likes: Int,
    val artists: Int,
)
