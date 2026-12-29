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
package com.maxrave.media3.di

import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.ContentMetadataMutations
import androidx.media3.datasource.cache.SimpleCache

private const val CACHED_LENGTH_KEY = "joseo_length"

/** The size of the file a googlevideo link serves, as the link says it, or null. */
internal fun lengthOfUrl(url: String): Long? = Regex("[?&]clen=(\\d+)").find(url)?.groupValues?.get(1)?.toLongOrNull()

/** The size of the file the bytes kept under [key] belong to; null if unknown. */
internal fun cachedStreamLength(
    cache: SimpleCache,
    key: String,
): Long? = cache.getContentMetadata(key).get(CACHED_LENGTH_KEY, -1L).takeIf { it >= 0 }

internal fun recordCachedStreamLength(
    cache: SimpleCache,
    key: String,
    url: String,
) {
    val length = lengthOfUrl(url) ?: return
    runCatching { cache.applyContentMetadataMutations(key, ContentMetadataMutations().set(CACHED_LENGTH_KEY, length)) }
}

/**
 * Whether [url] serves the very file that [itag] and [length] describe. What a song has on disk may only
 * be continued with the same file: YouTube does not always offer it again, and a piece of another one
 * behind it made a copy no player can read, so the song never played again until the cache was cleared.
 * What is not known does not count against it.
 */
internal fun isSameFile(
    itag: Int?,
    length: Long?,
    url: String,
): Boolean {
    val newItag = itagOfUrl(url)
    val newLength = lengthOfUrl(url)
    return (itag == null || newItag == null || itag == newItag) && (length == null || newLength == null || length == newLength)
}

/** Errors that say the copy on disk cannot be read, so asking for a new link alone would read it again. */
@UnstableApi
internal fun saysUnreadable(errorCode: Int): Boolean =
    errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
        errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
        errorCode == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE
