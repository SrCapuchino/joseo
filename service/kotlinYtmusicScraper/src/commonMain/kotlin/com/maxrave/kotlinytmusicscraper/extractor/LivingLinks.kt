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

import com.maxrave.common.AudioStep
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

private val CLIENT = Regex("[?&]c=([^&]+)")

/** The YouTube client a link was made for, as the link itself says. */
internal fun clientOf(url: String): String? = CLIENT.find(url)?.groupValues?.get(1)

/**
 * What the check reads of a link. It has to be asked for the way the player asks: with a HEAD, some of
 * YouTube's servers answer 403 to links they serve without trouble. SimpMusic checked with a HEAD, so a
 * good song was thrown away and looked up again, or not played at all: 2 of 8 songs measured on
 * 2026-12-27, every link of them refused by HEAD and served by GET at the same moment.
 */
internal const val CHECK_RANGE = "bytes=0-1"

/** One sound link of each client in the answer: what one of them gets, all of that client's get. */
internal fun List<Pair<Int, String>>.oneAudioLinkPerClient(): List<String> =
    filter { it.first in AudioStep.CHOICES }.distinctBy { clientOf(it.second) }.map { it.second }

/**
 * Keeps only the sound that really plays.
 *
 * With an account, one answer mixes links of several YouTube clients, and YouTube may refuse one of them
 * while it serves the other. SimpMusic tried ONE link at random: a refused one threw the song away, and
 * a good one let through refused links the player then failed on. Here each client is tried once and the
 * sound of the refused ones goes, so the same sound from another client is found instead. The pictures
 * are left as they came.
 *
 * Null when no sound plays at all.
 */
internal suspend fun List<Pair<Int, String>>.keepLivingAudio(isRefused: suspend (url: String) -> Boolean): List<Pair<Int, String>>? =
    coroutineScope {
        val refused =
            oneAudioLinkPerClient()
                .map { url -> async { url to isRefused(url) } }
                .awaitAll()
                .filter { it.second }
                .map { clientOf(it.first) }
                .toSet()
        filter { (itag, url) -> itag !in AudioStep.ITAGS || clientOf(url) !in refused }
            .takeIf { kept -> kept.any { it.first in AudioStep.CHOICES } }
    }
