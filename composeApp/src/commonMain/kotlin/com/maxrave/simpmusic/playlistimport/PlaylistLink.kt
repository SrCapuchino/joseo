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

package com.maxrave.simpmusic.playlistimport

import com.maxrave.domain.data.model.importdata.ImportData

/** A playlist or album in another service, named by a link the user pasted or shared. */
internal sealed interface PlaylistLink {
    data class Spotify(
        val album: Boolean,
        val id: String,
    ) : PlaylistLink

    data class Deezer(
        val album: Boolean,
        val id: String,
    ) : PlaylistLink

    /** The favourites in a Deezer profile, whose list has a number of its own. */
    data class DeezerLoved(
        val user: String,
    ) : PlaylistLink

    /** Apple's address carries the country and the name, so it is kept whole. */
    data class Apple(
        val url: String,
    ) : PlaylistLink

    /** What the apps' own Share buttons give: it has to be opened to know what it points at. */
    data class Short(
        val url: String,
    ) : PlaylistLink

    companion object {
        private val SPOTIFY =
            Regex("""(?:https?://open\.spotify\.com/(?:intl-[a-z-]+/)?(?:embed/)?(?:user/[^/\s]+/)?|\bspotify:)(playlist|album)[/:]([A-Za-z0-9]{22})""")
        private val DEEZER = Regex("""https?://(?:www\.)?deezer\.com/(?:[a-z]{2}(?:-[a-z]{2})?/)?(playlist|album)/(\d+)""")
        private val DEEZER_LOVED = Regex("""https?://(?:www\.)?deezer\.com/(?:[a-z]{2}(?:-[a-z]{2})?/)?profile/(\d+)""")
        private val APPLE = Regex("""https?://music\.apple\.com/[a-z]{2}/(?:playlist|album)/[^\s?#"'<>]+""")
        private val SHORT = Regex("""https?://(?:link\.deezer\.com|deezer\.page\.link|spotify\.link|spotify\.app\.link)/[^\s"'<>]+""")

        /** The first list named anywhere in [text], since Share buttons put a sentence before the link. */
        fun find(text: String): PlaylistLink? {
            SPOTIFY.find(text)?.let { return Spotify(it.groupValues[1] == "album", it.groupValues[2]) }
            DEEZER.find(text)?.let { return Deezer(it.groupValues[1] == "album", it.groupValues[2]) }
            DEEZER_LOVED.find(text)?.let { return DeezerLoved(it.groupValues[1]) }
            APPLE.find(text)?.let { return Apple(it.value.replaceFirst("http://", "https://")) }
            SHORT.find(text)?.let { return Short(it.value.replaceFirst("http://", "https://")) }
            return null
        }
    }
}

/** A song as another service names it. */
internal data class SourceSong(
    val title: String,
    val artists: List<String>,
    val album: String? = null,
    val seconds: Int = 0,
)

/** A list read from another service, before any of it has been looked up here. */
internal data class SourcePlaylist(
    val name: String,
    val songs: List<SourceSong>,
    val cover: String? = null,
    /** The service showed only the beginning of the list. */
    val partial: Boolean = false,
    /** Sent from another Joseo: the very songs, so there is nothing to look up. */
    val exact: ImportData? = null,
    /** The person's favourites there, newest first: they belong in the likes here. */
    val loved: Boolean = false,
)
