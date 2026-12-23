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
package com.maxrave.simpmusic.ui.screen.library.joseo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maxrave.domain.data.entities.AlbumEntity
import com.maxrave.domain.data.entities.LocalPlaylistEntity
import com.maxrave.domain.data.entities.PlaylistEntity
import com.maxrave.domain.data.entities.PodcastsEntity
import com.maxrave.domain.data.model.library.LibraryCollectionPreview
import com.maxrave.domain.data.model.library.LibraryOverview
import com.maxrave.domain.data.type.PlaylistType
import com.maxrave.simpmusic.Platform
import com.maxrave.simpmusic.getPlatform
import com.maxrave.simpmusic.ui.component.SleeveFan
import com.maxrave.simpmusic.ui.component.joseo.SHELF_EDGE
import com.maxrave.simpmusic.ui.component.joseo.glassCard
import com.maxrave.simpmusic.ui.component.joseo.ShelfCover
import com.maxrave.simpmusic.ui.component.joseo.SubtitleText
import com.maxrave.simpmusic.ui.component.joseo.playlistHolder
import com.maxrave.simpmusic.ui.component.rememberHolderPainter
import com.maxrave.simpmusic.ui.component.taste.libraryCardColor
import com.maxrave.simpmusic.ui.icon.GraphicEq
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.navigation.destination.list.AlbumDestination
import com.maxrave.simpmusic.ui.navigation.destination.list.LocalPlaylistDestination
import com.maxrave.simpmusic.ui.navigation.destination.list.PlaylistDestination
import com.maxrave.simpmusic.ui.navigation.destination.list.PodcastDestination
import com.maxrave.simpmusic.ui.screen.library.LibraryDynamicPlaylistType
import com.maxrave.simpmusic.ui.theme.typo
import com.maxrave.simpmusic.viewModel.LibrarySidebarItem
import com.maxrave.simpmusic.viewModel.LibrarySidebarKind
import com.maxrave.simpmusic.viewModel.searchWords
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.home_downloads
import simpmusic.composeapp.generated.resources.home_favorites
import simpmusic.composeapp.generated.resources.library_artist_count
import simpmusic.composeapp.generated.resources.library_cached
import simpmusic.composeapp.generated.resources.library_filter_albums
import simpmusic.composeapp.generated.resources.library_filter_all
import simpmusic.composeapp.generated.resources.library_filter_artists
import simpmusic.composeapp.generated.resources.library_filter_downloaded
import simpmusic.composeapp.generated.resources.library_filter_playlists
import simpmusic.composeapp.generated.resources.library_filter_podcasts
import simpmusic.composeapp.generated.resources.library_filter_recent
import simpmusic.composeapp.generated.resources.library_most_played
import simpmusic.composeapp.generated.resources.library_playing
import simpmusic.composeapp.generated.resources.liked_songs_count
import simpmusic.composeapp.generated.resources.search_kind_album
import simpmusic.composeapp.generated.resources.search_kind_artist
import simpmusic.composeapp.generated.resources.search_kind_playlist
import simpmusic.composeapp.generated.resources.search_kind_podcast

// Added for Joseo: the pieces of Library, and which items each chip shows.

/** The chips of Library. */
internal enum class LibraryFilter(
    val title: StringResource,
    val kind: LibrarySidebarKind? = null,
) {
    ALL(Res.string.library_filter_all),
    PLAYLISTS(Res.string.library_filter_playlists, LibrarySidebarKind.PLAYLIST),
    ALBUMS(Res.string.library_filter_albums, LibrarySidebarKind.ALBUM),
    ARTISTS(Res.string.library_filter_artists, LibrarySidebarKind.ARTIST),
    PODCASTS(Res.string.library_filter_podcasts, LibrarySidebarKind.PODCAST),
    DOWNLOADED(Res.string.library_filter_downloaded),
    RECENT(Res.string.library_filter_recent),
}

/** The chips worth showing: a kind the listener has nothing of gets none, except the selected one. */
internal fun shownFilters(
    items: List<LibrarySidebarItem>,
    downloaded: List<LibrarySidebarItem>,
    selected: LibraryFilter,
): List<LibraryFilter> =
    LibraryFilter.entries.filter { filter ->
        filter == selected ||
            when (filter) {
                LibraryFilter.ALL, LibraryFilter.RECENT, LibraryFilter.PLAYLISTS -> true
                LibraryFilter.DOWNLOADED -> downloaded.isNotEmpty()
                else -> items.any { it.kind == filter.kind }
            }
    }

/** What a chip lists: newest first or by name, and only what every typed word starts a word of. */
internal fun libraryList(
    items: List<LibrarySidebarItem>,
    downloaded: List<LibrarySidebarItem>,
    filter: LibraryFilter,
    byName: Boolean,
    query: String,
): List<LibrarySidebarItem> {
    val typed = searchWords(query)
    val chosen =
        when {
            filter == LibraryFilter.DOWNLOADED -> downloaded
            filter.kind != null -> items.filter { it.kind == filter.kind }
            else -> items
        }
    val found =
        if (typed.isEmpty()) {
            chosen
        } else {
            chosen.filter { item ->
                val words = searchWords(item.title + " " + item.subtitle.orEmpty())
                typed.all { word -> words.any { it.startsWith(word) } }
            }
        }
    return if (byName) found.sortedBy { searchWords(it.title).joinToString(" ") } else found.sortedByDescending { it.addedAt }
}

/** A downloaded list as a Library row. Albums can be downloaded without being saved. */
internal fun PlaylistType.toLibraryItem(): LibrarySidebarItem? =
    when (this) {
        is LocalPlaylistEntity ->
            LibrarySidebarItem(
                key = "local_$id",
                kind = LibrarySidebarKind.PLAYLIST,
                title = title,
                subtitle = null,
                thumbnail = thumbnail,
                addedAt = downloadedAt ?: inLibrary,
                destination = LocalPlaylistDestination(id),
                queueId = null,
                trackCount = tracks?.size ?: 0,
            )
        is PlaylistEntity ->
            LibrarySidebarItem("playlist_$id", LibrarySidebarKind.PLAYLIST, title, author, thumbnails, downloadedAt ?: inLibrary, PlaylistDestination(id), id)
        is AlbumEntity ->
            LibrarySidebarItem(
                "album_$browseId",
                LibrarySidebarKind.ALBUM,
                title,
                artistName?.joinToString(", "),
                thumbnails,
                downloadedAt ?: inLibrary,
                AlbumDestination(browseId),
                browseId,
            )
        is PodcastsEntity ->
            LibrarySidebarItem("podcast_$podcastId", LibrarySidebarKind.PODCAST, title, authorName, thumbnail, inLibrary, PodcastDestination(podcastId), podcastId)
        else -> null
    }

/** Favourites, downloads, most played and, on the phone, what is cached: two by two, one thumb away. */
@Composable
internal fun LibraryCollections(
    overview: LibraryOverview?,
    cached: LibraryCollectionPreview?,
    onOpen: (LibraryDynamicPlaylistType) -> Unit,
) {
    Column(
        modifier = Modifier.padding(horizontal = SHELF_EDGE, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CollectionTile(Res.string.home_favorites, overview?.favorite, Modifier.weight(1f)) { onOpen(LibraryDynamicPlaylistType.Favorite) }
            CollectionTile(Res.string.home_downloads, overview?.downloaded, Modifier.weight(1f)) { onOpen(LibraryDynamicPlaylistType.Downloaded) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CollectionTile(Res.string.library_most_played, overview?.mostPlayed, Modifier.weight(1f)) { onOpen(LibraryDynamicPlaylistType.MostPlayed) }
            if (getPlatform() == Platform.Android) {
                CollectionTile(Res.string.library_cached, cached, Modifier.weight(1f)) { onOpen(LibraryDynamicPlaylistType.Cached) }
            } else {
                CollectionTile(Res.string.library_filter_artists, overview?.followed, Modifier.weight(1f), artists = true) {
                    onOpen(LibraryDynamicPlaylistType.Followed)
                }
            }
        }
    }
}

@Composable
private fun CollectionTile(
    title: StringResource,
    preview: LibraryCollectionPreview?,
    modifier: Modifier,
    artists: Boolean = false,
    onClick: () -> Unit,
) {
    val container = libraryCardColor()
    // The name takes the whole width: beside the covers it broke mid-word on a narrow phone.
    Column(
        modifier =
            modifier
                .glassCard(RoundedCornerShape(16.dp))
                .clickable(onClick = onClick)
                .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 8.dp),
    ) {
        Text(
            text = stringResource(title),
            style = typo().titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(modifier = Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                if (preview != null) {
                    val plural = if (artists) Res.plurals.library_artist_count else Res.plurals.liked_songs_count
                    SubtitleText(pluralStringResource(plural, preview.count, preview.count))
                }
            }
            SleeveFan(
                thumbnails = preview?.thumbnails,
                slots = 2,
                sleeve = 40.dp,
                spread = 16.dp,
                tilt = 9f,
                round = artists,
                ring = container,
                modifier = Modifier.size(width = 60.dp, height = 48.dp),
            )
        }
    }
}

/** One playlist, album, artist or podcast. */
@Composable
internal fun LibraryListRow(
    item: LibrarySidebarItem,
    playing: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val round = item.kind == LibrarySidebarKind.ARTIST
    val kind =
        stringResource(
            when (item.kind) {
                LibrarySidebarKind.PLAYLIST -> Res.string.search_kind_playlist
                LibrarySidebarKind.ALBUM -> Res.string.search_kind_album
                LibrarySidebarKind.ARTIST -> Res.string.search_kind_artist
                LibrarySidebarKind.PODCAST -> Res.string.search_kind_podcast
            },
        )
    val count = item.trackCount
    val detail = if (count != null) pluralStringResource(Res.plurals.liked_songs_count, count, count) else item.subtitle
    Row(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = SHELF_EDGE).heightIn(min = 72.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShelfCover(
            item.thumbnail,
            if (item.kind == LibrarySidebarKind.PLAYLIST) playlistHolder(item.title, 56.dp) else rememberHolderPainter(square = true),
            Modifier.size(56.dp).clip(if (round) CircleShape else RoundedCornerShape(8.dp)),
        )
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                text = item.title,
                style = typo().labelMedium,
                color = if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            SubtitleText(if (detail.isNullOrBlank()) kind else "$kind · $detail")
        }
        if (playing) {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                Icon(SimpIcons.GraphicEq, stringResource(Res.string.library_playing), tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
