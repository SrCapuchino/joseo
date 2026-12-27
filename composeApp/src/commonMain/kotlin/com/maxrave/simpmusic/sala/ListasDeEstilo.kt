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


package com.maxrave.simpmusic.sala

import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.domain.data.model.streams.YouTubeWatchEndpoint
import com.maxrave.domain.repository.SearchRepository
import com.maxrave.domain.repository.SongRepository
import com.maxrave.domain.utils.Resource
import com.maxrave.logger.Logger
import kotlinx.coroutines.flow.firstOrNull

// Added for Joseo.

/** The songs of a style, out of YouTube Music's own playlists. For the rooms and for Home. */
class ListasDeEstilo(
    private val searchRepository: SearchRepository,
    private val songRepository: SongRepository,
) {
    private val playlists = mutableMapOf<SalaStyle, List<Pair<String, String>>>()
    private val used = mutableSetOf<String>()

    /** Songs of [style], those of [mood] if it can be. Another playlist every time while there are any left. */
    suspend fun songs(
        style: SalaStyle,
        mood: SalaMood? = null,
    ): List<Track> = nextList(style, mood)?.let { songsOf(it) }?.ifEmpty { null } ?: songsOf("RDAMVM" + style.song, style.song)

    fun forgetUsed() = used.clear()

    /** One of the style's playlists that has not been used yet, or any of them once all have. */
    private suspend fun nextList(
        style: SalaStyle,
        mood: SalaMood?,
    ): String? {
        val lists =
            playlists[style] ?: searchRepository
                .getSearchDataFeaturedPlaylist(style.query)
                .firstOrNull { it is Resource.Success || it is Resource.Error }
                ?.data
                .orEmpty()
                .map { it.browseId.removePrefix("VL") to it.title }
                .also { if (it.isNotEmpty()) playlists[style] = it }
        val fitting = playlistsFor(style, mood, lists.map { it.second }).map { lists[it].first }
        val pick = fitting.filter { it !in used }.ifEmpty { fitting }.take(3).randomOrNull() ?: return null
        used += pick
        return pick
    }

    suspend fun songsOf(
        listId: String,
        videoId: String? = null,
    ): List<Track> =
        songRepository
            .getRadioFromEndpoint(YouTubeWatchEndpoint(videoId = videoId, playlistId = listId))
            .firstOrNull { it is Resource.Success || it is Resource.Error }
            ?.data
            ?.first
            .orEmpty()
            .also { Logger.i(TAG, "$listId: ${it.size} songs") }

    private companion object {
        const val TAG = "ListasDeEstilo"
    }
}
