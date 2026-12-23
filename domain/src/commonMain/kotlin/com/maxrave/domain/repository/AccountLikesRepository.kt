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

/** Brings the songs liked in the signed-in YouTube Music account over to Favorites. Only reads the account. */
interface AccountLikesRepository {
    /** Can be run again at any time: it adds the likes that are missing and never takes one away. */
    fun bring(): Flow<AccountLikes>
}

sealed interface AccountLikes {
    /** [songs] read so far. */
    data class Reading(
        val songs: Int,
    ) : AccountLikes

    data class Done(
        val added: Int,
        /** How many were already liked here. */
        val already: Int,
        /** False when YouTube stopped answering halfway; what had arrived is saved. */
        val whole: Boolean,
    ) : AccountLikes

    data object SignedOut : AccountLikes

    /** YouTube answered without a single song: no likes there, or a session it no longer takes. */
    data object Nothing : AccountLikes

    data object NoConnection : AccountLikes
}
