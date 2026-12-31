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
package com.maxrave.simpmusic.ui.screen.other.joseo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.maxrave.domain.data.entities.SongEntity
import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.domain.data.model.mood.Mood
import com.maxrave.domain.data.model.searchResult.albums.AlbumsResult
import com.maxrave.domain.data.model.searchResult.artists.ArtistsResult
import com.maxrave.domain.data.model.searchResult.playlists.PlaylistsResult
import com.maxrave.domain.data.model.searchResult.songs.SongsResult
import com.maxrave.domain.data.model.searchResult.videos.VideosResult
import com.maxrave.domain.data.type.SearchResultType
import com.maxrave.domain.utils.connectArtists
import com.maxrave.domain.utils.toSongEntity
import com.maxrave.domain.utils.toTrack
import com.maxrave.simpmusic.expect.ui.DesktopMiniPlayerClearance
import com.maxrave.simpmusic.expect.ui.VerticalScrollBar
import com.maxrave.simpmusic.ui.component.ArtistFullWidthItems
import com.maxrave.simpmusic.ui.component.Chip
import com.maxrave.simpmusic.ui.component.EndOfPage
import com.maxrave.simpmusic.ui.component.MoodCategoryCard
import com.maxrave.simpmusic.ui.component.PlaylistFullWidthItems
import com.maxrave.simpmusic.ui.component.ShimmerSearchItem
import com.maxrave.simpmusic.ui.component.SongFullWidthItems
import com.maxrave.simpmusic.ui.component.joseo.COVER_COLOURS
import com.maxrave.simpmusic.ui.component.joseo.SHELF_EDGE
import com.maxrave.simpmusic.ui.component.joseo.ShelfCard
import com.maxrave.simpmusic.ui.component.joseo.ShelfCover
import com.maxrave.simpmusic.ui.component.joseo.ShelfHeader
import com.maxrave.simpmusic.ui.component.joseo.SubtitleText
import com.maxrave.simpmusic.ui.component.joseo.TitleText
import com.maxrave.simpmusic.ui.component.joseo.flatCard
import com.maxrave.simpmusic.ui.component.joseo.playlistHolder
import com.maxrave.simpmusic.ui.component.rememberHolderPainter
import com.maxrave.simpmusic.ui.component.selection.SongSelectionState
import com.maxrave.simpmusic.ui.icon.ArrowOutward
import com.maxrave.simpmusic.ui.icon.Close
import com.maxrave.simpmusic.ui.icon.History
import com.maxrave.simpmusic.ui.icon.MoreVert
import com.maxrave.simpmusic.ui.icon.PlayArrow
import com.maxrave.simpmusic.ui.icon.Search
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.theme.typo
import com.maxrave.simpmusic.viewModel.HomeArtist
import com.maxrave.simpmusic.viewModel.JoseoSearchState
import com.maxrave.simpmusic.viewModel.LibraryItem
import com.maxrave.simpmusic.viewModel.LibraryKind
import com.maxrave.simpmusic.viewModel.OVERVIEW_PARTS
import com.maxrave.simpmusic.viewModel.SearchPart
import com.maxrave.simpmusic.viewModel.SearchType
import com.maxrave.simpmusic.viewModel.resultId
import com.maxrave.simpmusic.viewModel.topResult
import org.jetbrains.compose.resources.stringResource
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.albums
import simpmusic.composeapp.generated.resources.artists
import simpmusic.composeapp.generated.resources.error_occurred
import simpmusic.composeapp.generated.resources.home_artists
import simpmusic.composeapp.generated.resources.playlists
import simpmusic.composeapp.generated.resources.retry
import simpmusic.composeapp.generated.resources.search_clear_all
import simpmusic.composeapp.generated.resources.search_complete
import simpmusic.composeapp.generated.resources.search_explore
import simpmusic.composeapp.generated.resources.search_in_library
import simpmusic.composeapp.generated.resources.search_kind_album
import simpmusic.composeapp.generated.resources.search_kind_artist
import simpmusic.composeapp.generated.resources.search_kind_playlist
import simpmusic.composeapp.generated.resources.search_kind_podcast
import simpmusic.composeapp.generated.resources.search_kind_song
import simpmusic.composeapp.generated.resources.search_kind_video
import simpmusic.composeapp.generated.resources.search_nothing
import simpmusic.composeapp.generated.resources.search_nothing_hint
import simpmusic.composeapp.generated.resources.search_options
import simpmusic.composeapp.generated.resources.search_recent
import simpmusic.composeapp.generated.resources.search_remove
import simpmusic.composeapp.generated.resources.search_top
import simpmusic.composeapp.generated.resources.songs

// Added for Joseo: the pages under the search field. They take data and callbacks only, so they can
// be rendered to an image in a test.

/** What the pages can ask for. */
internal class SearchActions(
    val onSearch: (String) -> Unit = {},
    val onComplete: (String) -> Unit = {},
    val onForget: (String) -> Unit = {},
    val onForgetAll: () -> Unit = {},
    val onPlay: (Track) -> Unit = {},
    val onPlayVideo: (Track) -> Unit = {},
    val onSongMenu: (SongEntity) -> Unit = {},
    val onQueue: (Track) -> Unit = {},
    val onArtist: (String) -> Unit = {},
    val onAlbum: (String) -> Unit = {},
    val onPlaylist: (String) -> Unit = {},
    val onLocalPlaylist: (Long) -> Unit = {},
    val onPodcast: (String) -> Unit = {},
    val onGenre: (String) -> Unit = {},
    val onGenreShown: (String) -> Unit = {},
    val onShow: (SearchType) -> Unit = {},
    val onRetry: () -> Unit = {},
)

private const val RECENT_CHIPS = 8
private const val OVERVIEW_SONGS = 5
private const val SHELF_ITEMS = 12

/** Before searching: the last searches, the listener's artists and the genres. */
@Composable
internal fun SearchStart(
    state: JoseoSearchState,
    genres: Mood?,
    genreCovers: Map<String, String>,
    listState: LazyListState,
    top: Dp,
    actions: SearchActions,
) {
    StayOnTop(listState, state.history, state.artists, genres)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = ((minOf(maxWidth, 1400.dp) - SHELF_EDGE * 2 + 12.dp) / (160.dp + 12.dp)).toInt().coerceIn(2, 5)
        LazyColumn(
            modifier = Modifier.widthIn(max = 1400.dp).fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(top = top),
        ) {
            if (state.history.isNotEmpty()) {
                item(key = "recent") {
                    ShelfHeader(stringResource(Res.string.search_recent))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = SHELF_EDGE),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(state.history.take(RECENT_CHIPS), key = { it }) { query ->
                            Box(Modifier.widthIn(max = 240.dp)) { Chip(text = query) { actions.onSearch(query) } }
                        }
                    }
                }
            }
            if (state.artists.isNotEmpty()) {
                item(key = "artists") { ArtistCircles(stringResource(Res.string.home_artists), state.artists, actions) }
            }
            genres?.sections?.forEachIndexed { index, section ->
                item(key = "genres$index") {
                    // The first group's own name says nothing next to the one above it.
                    ShelfHeader(if (index == 0) stringResource(Res.string.search_explore) else section.title)
                }
                itemsIndexed(section.items.chunked(columns), key = { _, row -> "$index/${row.first().params}" }) { line, row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = SHELF_EDGE).padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        row.forEachIndexed { place, genre ->
                            // Asked for as the row comes into view, so what is never seen costs nothing.
                            LaunchedEffect(genre.params) { actions.onGenreShown(genre.params) }
                            MoodCategoryCard(
                                title = genre.title,
                                artworkUrl = genreCovers[genre.params],
                                modifier = Modifier.weight(1f),
                                // By place, a step of three a line: no two neighbours alike in any width.
                                colour = COVER_COLOURS[(place + line * 3) % COVER_COLOURS.size],
                            ) { actions.onGenre(genre.params) }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            item(key = "end") { EndOfPage(withoutCredit = true) }
        }
        VerticalScrollBar(listState, Modifier.padding(top = top, bottom = DesktopMiniPlayerClearance))
    }
}

/** The field is open and empty: every past search, each with its own way out. */
@Composable
internal fun SearchHistoryPage(
    history: List<String>,
    listState: LazyListState,
    top: Dp,
    actions: SearchActions,
) {
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(top = top)) {
            if (history.isNotEmpty()) {
                item(key = "title") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = SHELF_EDGE, end = 8.dp, top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(Res.string.search_recent),
                            style = typo().titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = actions.onForgetAll) {
                            Text(stringResource(Res.string.search_clear_all), style = typo().labelMedium, color = LocalContentColor.current)
                        }
                    }
                }
            }
            items(history, key = { "q/$it" }) { query ->
                QueryRow(query, SimpIcons.History, Modifier.animateItem(), onClick = { actions.onSearch(query) }) {
                    IconButton(onClick = { actions.onForget(query) }) {
                        Icon(
                            SimpIcons.Close,
                            contentDescription = stringResource(Res.string.search_remove, query),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            item(key = "end") { EndOfPage(withoutCredit = true) }
        }
        VerticalScrollBar(listState, Modifier.padding(top = top, bottom = DesktopMiniPlayerClearance))
    }
}

/** While typing: the listener's own music first, then what to search for, then direct hits. */
@Composable
internal fun SearchSuggestions(
    state: JoseoSearchState,
    listState: LazyListState,
    top: Dp,
    actions: SearchActions,
) {
    StayOnTop(listState, state.fromLibrary, state.suggestedQueries)
    // What the library already found is not repeated below.
    val own = state.fromLibrary.map { it.id }.toSet()
    val suggested = state.suggestedItems.distinctBy(::resultId).filter { resultId(it) !in own }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(top = top)) {
            if (state.fromLibrary.isNotEmpty()) {
                item(key = "library") { GroupTitle(stringResource(Res.string.search_in_library)) }
                items(state.fromLibrary, key = { "l/${it.kind}/${it.id}" }) { item -> LibraryRow(item, actions) }
                item(key = "library end") { Spacer(Modifier.size(12.dp)) }
            }
            items(state.suggestedQueries.distinct(), key = { "q/$it" }) { query ->
                QueryRow(query, SimpIcons.Search, onClick = { actions.onSearch(query) }) {
                    IconButton(onClick = { actions.onComplete(query) }) {
                        Icon(
                            SimpIcons.ArrowOutward,
                            contentDescription = stringResource(Res.string.search_complete, query),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            items(suggested, key = { "s/${resultId(it)}" }) { result ->
                val song = (result as? SongsResult)?.toTrack() ?: (result as? VideosResult)?.toTrack()
                ItemRow(
                    title = result.title(),
                    subtitle = result.subtitle(),
                    cover = result.cover(),
                    shape = if (result is ArtistsResult) CircleShape else RoundedCornerShape(6.dp),
                    onClick = { result.open(actions) },
                    onMenu = song?.let { { actions.onSongMenu(it.toSongEntity()) } },
                )
            }
            item(key = "end") { EndOfPage(withoutCredit = true) }
        }
        VerticalScrollBar(listState, Modifier.padding(top = top, bottom = DesktopMiniPlayerClearance))
    }
}

/** The answer: an overview for All, one long list for any other chip. */
@Composable
internal fun SearchResults(
    state: JoseoSearchState,
    playingId: String,
    selection: SongSelectionState,
    listState: LazyListState,
    top: Dp,
    actions: SearchActions,
) {
    val shown = if (state.type == SearchType.ALL) OVERVIEW_PARTS else listOf(state.type)
    val parts = shown.map { state.parts[it] ?: SearchPart.Loading }
    // The best result is an artist or a song, so it waits for both rather than change under the finger.
    val waiting = if (state.type == SearchType.ALL) parts.take(2).any { it is SearchPart.Loading } else parts.single() is SearchPart.Loading
    val settled = parts.none { it is SearchPart.Loading }
    val nothing = parts.all { it !is SearchPart.Found || it.items.isEmpty() }
    when {
        settled && nothing && parts.any { it is SearchPart.Failed } ->
            Message(stringResource(Res.string.error_occurred), null, top) {
                Button(onClick = actions.onRetry) {
                    Text(stringResource(Res.string.retry), style = typo().labelMedium, color = LocalContentColor.current)
                }
            }

        settled && nothing ->
            Message(stringResource(Res.string.search_nothing, state.query), stringResource(Res.string.search_nothing_hint), top)

        waiting ->
            LazyColumn(contentPadding = PaddingValues(top = top), userScrollEnabled = false) { items(10) { ShimmerSearchItem() } }

        else ->
            Box(Modifier.fillMaxSize()) {
                LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(top = top)) {
                    if (state.type == SearchType.ALL) {
                        overview(state, playingId, selection, actions)
                    } else {
                        items(state.items(state.type), key = { resultId(it) }) { ResultRow(it, playingId, selection, actions) }
                    }
                    item(key = "end") { EndOfPage(withoutCredit = true) }
                }
                VerticalScrollBar(listState, Modifier.padding(top = top, bottom = DesktopMiniPlayerClearance))
            }
    }
}

/** The songs of the All page: what its list shows and Select all picks. */
internal fun JoseoSearchState.overviewSongs(): List<SearchResultType> {
    val best = topResult(query, items(SearchType.SONGS), items(SearchType.ARTISTS))
    return items(SearchType.SONGS).filter { it != best }.take(OVERVIEW_SONGS)
}

private fun LazyListScope.overview(
    state: JoseoSearchState,
    playingId: String,
    selection: SongSelectionState,
    actions: SearchActions,
) {
    val best = topResult(state.query, state.items(SearchType.SONGS), state.items(SearchType.ARTISTS))
    if (best != null) item(key = "best") { BestResult(best, actions) }
    val songs = state.overviewSongs()
    if (songs.isNotEmpty()) {
        item(key = "songs") { ShelfHeader(stringResource(Res.string.songs), onSeeAll = { actions.onShow(SearchType.SONGS) }) }
        items(songs, key = { "song/${resultId(it)}" }) { ResultRow(it, playingId, selection, actions) }
    }
    val artists = state.items(SearchType.ARTISTS).filterIsInstance<ArtistsResult>().filter { it != best }.take(SHELF_ITEMS)
    if (artists.isNotEmpty()) {
        item(key = "artists") {
            ArtistCircles(
                stringResource(Res.string.artists),
                artists.map { HomeArtist(it.browseId, it.artist, it.cover()) },
                actions,
            ) { actions.onShow(SearchType.ARTISTS) }
        }
    }
    val albums = state.items(SearchType.ALBUMS).filterIsInstance<AlbumsResult>().take(SHELF_ITEMS)
    if (albums.isNotEmpty()) {
        item(key = "albums") {
            ShelfHeader(stringResource(Res.string.albums), onSeeAll = { actions.onShow(SearchType.ALBUMS) })
            LazyRow(contentPadding = PaddingValues(horizontal = SHELF_EDGE), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(albums, key = { it.browseId }) { album ->
                    ShelfCard(
                        width = 140.dp,
                        title = album.title,
                        subtitle = listOf(album.artists.map { it.name }.connectArtists(), album.year).filter { it.isNotBlank() }.joinToString(" · "),
                        cover = album.cover(),
                        onClick = { actions.onAlbum(album.browseId) },
                    )
                }
            }
        }
    }
    val lists = state.items(SearchType.PLAYLISTS).filterIsInstance<PlaylistsResult>().take(SHELF_ITEMS)
    if (lists.isNotEmpty()) {
        item(key = "playlists") {
            ShelfHeader(stringResource(Res.string.playlists), onSeeAll = { actions.onShow(SearchType.PLAYLISTS) })
            LazyRow(contentPadding = PaddingValues(horizontal = SHELF_EDGE), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(lists, key = { it.browseId }) { list ->
                    ShelfCard(
                        width = 140.dp,
                        title = list.title,
                        subtitle = list.author,
                        cover = list.cover(),
                        holder = playlistHolder(list.title, 140.dp),
                        onClick = { list.open(actions) },
                    )
                }
            }
        }
    }
}

/** The one the listener most likely meant, big enough to hit without aiming. */
@Composable
private fun BestResult(
    result: SearchResultType,
    actions: SearchActions,
) {
    val song = (result as? SongsResult)?.toTrack()
    Column(Modifier.padding(horizontal = SHELF_EDGE)) {
        Text(
            text = stringResource(Res.string.search_top),
            style = typo().titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 16.dp, bottom = 12.dp),
        )
        Row(
            modifier =
                Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .flatCard(RoundedCornerShape(16.dp))
                    .combinedClickable(
                        onClick = { result.open(actions) },
                        onLongClick = song?.let { { actions.onSongMenu(it.toSongEntity()) } },
                    ).padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                ShelfCover(
                    result.cover(),
                    rememberHolderPainter(square = true),
                    Modifier.size(80.dp).clip(if (song == null) CircleShape else RoundedCornerShape(10.dp)),
                )
                if (song != null) {
                    // The whole card plays; this only says so.
                    Box(
                        modifier = Modifier.padding(6.dp).size(30.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) { Icon(SimpIcons.PlayArrow, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp)) }
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(
                    text = result.title(),
                    style = typo().titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.size(2.dp))
                Text(
                    text = result.subtitle(),
                    style = typo().bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (song != null) {
                IconButton(onClick = { actions.onSongMenu(song.toSongEntity()) }) {
                    Icon(SimpIcons.MoreVert, stringResource(Res.string.search_options), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ResultRow(
    result: SearchResultType,
    playingId: String,
    selection: SongSelectionState,
    actions: SearchActions,
) {
    when (result) {
        is SongsResult -> SongRow(result.toTrack(), result.videoId, playingId, selection, actions, actions.onPlay)
        is VideosResult -> SongRow(result.toTrack(), result.videoId, playingId, selection, actions, actions.onPlayVideo)
        is AlbumsResult -> PlaylistFullWidthItems(result, onClickListener = { result.open(actions) })
        is PlaylistsResult -> PlaylistFullWidthItems(result, onClickListener = { result.open(actions) })
        is ArtistsResult -> ArtistFullWidthItems(result, onClickListener = { result.open(actions) })
    }
}

@Composable
private fun SongRow(
    track: Track,
    videoId: String,
    playingId: String,
    selection: SongSelectionState,
    actions: SearchActions,
    onPlay: (Track) -> Unit,
) = SongFullWidthItems(
    track = track,
    isPlaying = videoId == playingId,
    modifier = Modifier,
    onMoreClickListener = { actions.onSongMenu(track.toSongEntity()) },
    onClickListener = { onPlay(track) },
    onAddToQueue = { actions.onQueue(track) },
    selectionMode = selection.isActive,
    isSelected = selection.isSelected(videoId),
    onLongClick = { selection.start(it) },
    onSelectToggle = { selection.toggle(it) },
)

@Composable
private fun ArtistCircles(
    title: String,
    artists: List<HomeArtist>,
    actions: SearchActions,
    onSeeAll: (() -> Unit)? = null,
) {
    ShelfHeader(title, onSeeAll = onSeeAll)
    LazyRow(contentPadding = PaddingValues(horizontal = SHELF_EDGE), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(artists, key = { it.channelId }) { artist ->
            ShelfCard(
                width = 92.dp,
                title = artist.name,
                subtitle = null,
                cover = artist.picture,
                shape = CircleShape,
                centered = true,
                onClick = { actions.onArtist(artist.channelId) },
            )
        }
    }
}

@Composable
private fun LibraryRow(
    item: LibraryItem,
    actions: SearchActions,
) {
    val kind =
        when (item.kind) {
            LibraryKind.ARTIST -> stringResource(Res.string.search_kind_artist)
            LibraryKind.ALBUM -> stringResource(Res.string.search_kind_album)
            LibraryKind.SONG -> stringResource(Res.string.search_kind_song)
            LibraryKind.PLAYLIST, LibraryKind.SAVED_PLAYLIST -> stringResource(Res.string.search_kind_playlist)
        }
    val song = item.song
    ItemRow(
        title = item.title,
        subtitle = kindAnd(kind, item.subtitle),
        cover = item.cover,
        shape = if (item.kind == LibraryKind.ARTIST) CircleShape else RoundedCornerShape(6.dp),
        onClick = {
            when (item.kind) {
                LibraryKind.ARTIST -> actions.onArtist(item.id)
                LibraryKind.PLAYLIST -> item.id.toLongOrNull()?.let(actions.onLocalPlaylist)
                LibraryKind.SAVED_PLAYLIST -> actions.onPlaylist(item.id)
                LibraryKind.ALBUM -> actions.onAlbum(item.id)
                LibraryKind.SONG -> song?.toTrack()?.let(actions.onPlay)
            }
        },
        onMenu = song?.let { { actions.onSongMenu(it) } },
    )
}

@Composable
private fun ItemRow(
    title: String,
    subtitle: String,
    cover: String?,
    shape: Shape,
    onClick: () -> Unit,
    onMenu: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = SHELF_EDGE, end = 4.dp).heightIn(min = 60.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShelfCover(cover, rememberHolderPainter(square = true), Modifier.size(48.dp).clip(shape))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            TitleText(title)
            SubtitleText(subtitle)
        }
        if (onMenu != null) {
            IconButton(onClick = onMenu) {
                Icon(SimpIcons.MoreVert, stringResource(Res.string.search_options), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun QueryRow(
    query: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    action: @Composable () -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = SHELF_EDGE, end = 4.dp).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Text(
            text = query,
            style = typo().bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
        )
        action()
    }
}

@Composable
private fun GroupTitle(text: String) =
    Text(
        text = text,
        style = typo().titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(horizontal = SHELF_EDGE, vertical = 10.dp),
    )

@Composable
private fun Message(
    title: String,
    text: String?,
    top: Dp,
    action: @Composable () -> Unit = {},
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = top).padding(horizontal = 32.dp, vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = typo().titleMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
        if (text != null) Text(text, style = typo().bodyMedium, textAlign = TextAlign.Center)
        action()
    }
}

private fun kindAnd(
    kind: String,
    rest: String?,
): String = if (rest.isNullOrBlank()) kind else "$kind · $rest"

private fun SearchResultType.title(): String =
    when (this) {
        is SongsResult -> title.orEmpty()
        is VideosResult -> title
        is AlbumsResult -> title
        is ArtistsResult -> artist
        is PlaylistsResult -> title
        else -> ""
    }

@Composable
private fun SearchResultType.subtitle(): String =
    when (this) {
        is SongsResult -> kindAnd(stringResource(Res.string.search_kind_song), artists?.map { it.name }?.connectArtists())
        is VideosResult -> kindAnd(stringResource(Res.string.search_kind_video), artists?.map { it.name }?.connectArtists())
        is AlbumsResult -> kindAnd(stringResource(Res.string.search_kind_album), artists.map { it.name }.connectArtists())
        is ArtistsResult -> stringResource(Res.string.search_kind_artist)
        is PlaylistsResult ->
            kindAnd(stringResource(if (resultType == "Podcast") Res.string.search_kind_podcast else Res.string.search_kind_playlist), author)
        else -> ""
    }

private fun SearchResultType.cover(): String? =
    when (this) {
        is SongsResult -> thumbnails
        is VideosResult -> thumbnails
        is AlbumsResult -> thumbnails
        is ArtistsResult -> thumbnails
        is PlaylistsResult -> thumbnails
        else -> null
    }?.lastOrNull()?.url

private fun SearchResultType.open(actions: SearchActions) {
    when (this) {
        is SongsResult -> actions.onPlay(toTrack())
        is VideosResult -> actions.onPlayVideo(toTrack())
        is AlbumsResult -> actions.onAlbum(browseId)
        is ArtistsResult -> actions.onArtist(browseId)
        is PlaylistsResult -> if (resultType == "Podcast") actions.onPodcast(browseId) else actions.onPlaylist(browseId)
    }
}

/**
 * A list keeps in place the first row it shows, so what arrives late above that row would stay out of
 * sight: the page opened on its end. While nobody has scrolled, it stays on its first row.
 */
@Composable
private fun StayOnTop(
    listState: LazyListState,
    vararg content: Any?,
) {
    remember(*content) {
        Snapshot.withoutReadObservation {
            if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) listState.requestScrollToItem(0)
        }
    }
}
