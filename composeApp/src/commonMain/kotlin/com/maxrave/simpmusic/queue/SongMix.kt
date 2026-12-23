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
package com.maxrave.simpmusic.queue

import com.maxrave.domain.data.model.streams.YouTubeWatchEndpoint
import com.maxrave.domain.mediaservice.handler.MediaPlayerHandler
import com.maxrave.domain.mediaservice.handler.PlaylistType
import com.maxrave.domain.mediaservice.handler.playingId
import com.maxrave.domain.mediaservice.handler.songId
import com.maxrave.domain.mediaservice.handler.syncUpcoming
import com.maxrave.domain.repository.SongRepository
import com.maxrave.domain.utils.Resource
import kotlinx.coroutines.flow.firstOrNull

// Added for Joseo.

/** The mix of a song, as Deezer has it: more like this one, starting with what follows. */
class SongMix(
    private val songRepository: SongRepository,
    private val handler: MediaPlayerHandler,
) {
    /** Turns the queue into the playing song's mix. False when YouTube gave nothing to fill it with. */
    suspend fun fromPlaying(name: (title: String) -> String): Boolean {
        val item = handler.nowPlaying.value ?: return false
        val id = item.songId()
        val radioId = "RDAMVM$id"
        val answer =
            songRepository
                .getRadioFromEndpoint(YouTubeWatchEndpoint(videoId = id, playlistId = radioId))
                .firstOrNull { it is Resource.Success || it is Resource.Error }
        val (tracks, continuation) = (answer as? Resource.Success)?.data ?: return false
        val mix = tracks.filter { it.videoId != id }.distinctBy { it.videoId }
        if (mix.isEmpty()) return false
        // Another song was put on while YouTube answered: its queue is not ours to replace.
        if (handler.playingId() != id) return true
        handler.syncUpcoming(mix) {
            it.copy(
                playlistId = radioId,
                playlistName = name(item.metadata.title.orEmpty()),
                playlistType = PlaylistType.RADIO,
                continuation = continuation,
            )
        }
        return true
    }
}
