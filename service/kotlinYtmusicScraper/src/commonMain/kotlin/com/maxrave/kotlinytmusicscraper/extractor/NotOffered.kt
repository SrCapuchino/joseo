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

import kotlin.concurrent.Volatile

/**
 * The songs YouTube says it does not offer here, as opposed to those whose links it refused this time.
 *
 * The difference matters: a refused song plays on another try, and one that is not offered never does,
 * however many times it is asked for (Danny Elfman's "Alice's Theme", twelve times on 2026-12-29).
 */
object NotOffered {
    private const val MAX_ENTRIES = 64
    private val SAYS_SO = Regex("not available|unavailable|UNPLAYABLE", RegexOption.IGNORE_CASE)

    @Volatile
    private var songs: List<String> = emptyList()

    /** [reason] is what the extractor answered. A request to sign in is about the connection, not the song. */
    fun record(
        videoId: String,
        reason: String?,
    ) {
        if (reason == null || !SAYS_SO.containsMatchIn(reason) || "sign in" in reason.lowercase()) return
        songs = (songs - videoId + videoId).takeLast(MAX_ENTRIES)
    }

    fun forget(videoId: String) {
        if (videoId in songs) songs = songs - videoId
    }

    fun has(videoId: String): Boolean = videoId in songs
}

/** No way of asking for the song brought a link, because YouTube does not offer it here. */
class SongNotOfferedException(
    videoId: String,
) : RuntimeException("$videoId is not offered here")
