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
package com.maxrave.domain.mediaservice.handler

import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.domain.data.player.GenericMediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import kotlin.time.Duration.Companion.seconds

// Added for Joseo: what a song's mix and the rooms share, changing what comes next under the song
// that is playing.

/** The song's own id, without the mark its video rendition carries. */
fun GenericMediaItem.songId(): String = mediaId.removePrefix("Video")

fun MediaPlayerHandler.playingId(): String? = nowPlaying.value?.songId()?.ifBlank { null }

/** Where the playing song sits in the queue as it is shown, or -1 with nothing loaded. */
private fun MediaPlayerHandler.playingPosition(): Int = if (player.mediaItemCount == 0) -1 else currentOrderIndex()

/** What is waiting after the playing song. */
fun MediaPlayerHandler.upcomingTracks(): List<Track> =
    queueData.value
        ?.data
        ?.listTracks
        .orEmpty()
        .drop(playingPosition() + 1)

/**
 * The places of the [old] songs still to go in a queue of [size] that ends with [added] new ones, last
 * first. Counted from the end, because the songs already heard may be trimmed off the front meanwhile;
 * and only past the [playing] one, because skipping moves on into the old ones.
 */
internal fun oldOnesToRemove(
    size: Int,
    old: Int,
    added: Int,
    playing: Int,
): IntProgression {
    val end = size - added
    return end - 1 downTo maxOf(end - old, playing + 1, 0)
}

private val oneEditAtATime = Mutex()

/**
 * Makes [tracks] what comes after the playing song, which goes on sounding. Whatever already matches
 * stays, so the song about to start keeps what it has loaded. [describe] renames the queue.
 */
suspend fun MediaPlayerHandler.syncUpcoming(
    tracks: List<Track>,
    describe: ((QueueData.Data) -> QueueData.Data)? = null,
) = oneEditAtATime.withLock {
    withContext(Dispatchers.Main) {
        val waiting = upcomingTracks()
        val same = waiting.zip(tracks).takeWhile { (now, wanted) -> now.videoId == wanted.videoId }.size
        val missing = tracks.drop(same)
        val old = waiting.size - same
        // The new ones go in before the old ones go out. The other way round there were only the few that
        // stay for as long as it took, or for good when it was cut short, and Next stopped working after
        // them. With shuffle on the new ones land among the old, which then cannot be told by position.
        val addFirst = !player.shuffleModeEnabled
        if (addFirst && missing.isNotEmpty()) loadMoreCatalog(ArrayList(missing))
        val size = queueData.value?.data?.listTracks?.size ?: 0
        for (position in oldOnesToRemove(size, old, if (addFirst) missing.size else 0, playingPosition())) {
            val before = player.mediaItemCount
            removeMediaItem(position)
            // The player takes the song out in a step of its own, and with shuffle on the next position
            // only means the right song once it has.
            withTimeoutOrNull(1.seconds) { while (player.mediaItemCount >= before) yield() }
        }
        if (describe != null) queueData.value?.data?.let { setQueueData(describe(it)) }
        if (!addFirst && missing.isNotEmpty()) loadMoreCatalog(ArrayList(missing))
    }
}
