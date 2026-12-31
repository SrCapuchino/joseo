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

package com.maxrave.simpmusic.ui.screen.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.maxrave.domain.data.entities.LocalPlaylistEntity
import com.maxrave.domain.data.entities.SongEntity
import com.maxrave.domain.extension.now
import com.maxrave.domain.utils.connectArtists
import com.maxrave.simpmusic.Platform
import com.maxrave.simpmusic.escritorio.DesktopWelcome
import com.maxrave.simpmusic.escritorio.onRightClick
import com.maxrave.simpmusic.expect.ui.VerticalScrollBar
import com.maxrave.simpmusic.expect.ui.layerBackdrop
import com.maxrave.simpmusic.extension.isScrollingUp
import com.maxrave.simpmusic.getPlatform
import com.maxrave.simpmusic.sala.SalaBanner
import com.maxrave.simpmusic.ui.component.CreateActions
import com.maxrave.simpmusic.ui.component.EndOfModalBottomSheet
import com.maxrave.simpmusic.ui.component.EndOfPage
import com.maxrave.simpmusic.ui.component.NowPlayingBottomSheet
import com.maxrave.simpmusic.aparatos.DeviceOffer
import com.maxrave.simpmusic.ui.component.SheetHandle
import com.maxrave.simpmusic.ui.component.SheetSurface
import com.maxrave.simpmusic.ui.component.joseo.HeaderBlur
import com.maxrave.simpmusic.ui.component.joseo.SHELF_EDGE
import com.maxrave.simpmusic.ui.component.joseo.ShelfCard
import com.maxrave.simpmusic.ui.component.joseo.ShelfCover
import com.maxrave.simpmusic.ui.component.joseo.ShelfHeader
import com.maxrave.simpmusic.ui.component.joseo.SubtitleText
import com.maxrave.simpmusic.ui.component.joseo.TitleText
import com.maxrave.simpmusic.ui.component.joseo.flatCard
import com.maxrave.simpmusic.ui.component.joseo.playlistHolder
import com.maxrave.simpmusic.ui.component.joseo.rememberPageBackdrop
import com.maxrave.simpmusic.ui.component.rememberHolderPainter
import com.maxrave.simpmusic.ui.icon.Download
import com.maxrave.simpmusic.ui.icon.Favorite
import com.maxrave.simpmusic.ui.icon.KeyboardArrowDown
import com.maxrave.simpmusic.ui.icon.PlayArrow
import com.maxrave.simpmusic.ui.icon.Search
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.icon.Tune
import com.maxrave.simpmusic.ui.navigation.destination.home.HomeDestination
import com.maxrave.simpmusic.ui.navigation.destination.home.NotificationDestination
import com.maxrave.simpmusic.ui.navigation.destination.home.SettingsDestination
import com.maxrave.simpmusic.ui.navigation.destination.library.LibraryDynamicPlaylistDestination
import com.maxrave.simpmusic.ui.navigation.destination.list.AlbumDestination
import com.maxrave.simpmusic.ui.navigation.destination.list.ArtistDestination
import com.maxrave.simpmusic.ui.navigation.destination.list.LocalPlaylistDestination
import com.maxrave.simpmusic.ui.navigation.destination.list.PlaylistDestination
import com.maxrave.simpmusic.ui.navigation.destination.search.SearchDestination
import com.maxrave.simpmusic.ui.screen.home.joseo.DailyShelf
import com.maxrave.simpmusic.ui.screen.home.joseo.FlowShelf
import com.maxrave.simpmusic.ui.screen.home.joseo.InspiredShelf
import com.maxrave.simpmusic.ui.screen.home.joseo.isWide
import com.maxrave.simpmusic.ui.screen.library.LibraryDynamicPlaylistType
import com.maxrave.simpmusic.ui.theme.LocalLiquidGlassEnabled
import com.maxrave.simpmusic.ui.theme.typo
import com.maxrave.simpmusic.viewModel.HomeAlbum
import com.maxrave.simpmusic.viewModel.HomeArtist
import com.maxrave.simpmusic.viewModel.HomePlace
import com.maxrave.simpmusic.viewModel.HomePlaceKind
import com.maxrave.simpmusic.viewModel.HomeSection
import com.maxrave.simpmusic.viewModel.HomeSectionSetting
import com.maxrave.simpmusic.viewModel.MusiquitaHomeViewModel
import com.maxrave.simpmusic.viewModel.SharedViewModel
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.flow_flow
import simpmusic.composeapp.generated.resources.good_afternoon
import simpmusic.composeapp.generated.resources.good_evening
import simpmusic.composeapp.generated.resources.good_morning
import simpmusic.composeapp.generated.resources.good_night
import simpmusic.composeapp.generated.resources.home_albums
import simpmusic.composeapp.generated.resources.home_artists
import simpmusic.composeapp.generated.resources.home_customize
import simpmusic.composeapp.generated.resources.home_customize_description
import simpmusic.composeapp.generated.resources.home_daily
import simpmusic.composeapp.generated.resources.home_downloads
import simpmusic.composeapp.generated.resources.home_empty_action
import simpmusic.composeapp.generated.resources.home_empty_description
import simpmusic.composeapp.generated.resources.home_empty_title
import simpmusic.composeapp.generated.resources.home_favorites
import simpmusic.composeapp.generated.resources.home_forgotten
import simpmusic.composeapp.generated.resources.home_inspired
import simpmusic.composeapp.generated.resources.home_most_played
import simpmusic.composeapp.generated.resources.home_move_down
import simpmusic.composeapp.generated.resources.home_move_up
import simpmusic.composeapp.generated.resources.home_new_releases
import simpmusic.composeapp.generated.resources.home_playlists
import simpmusic.composeapp.generated.resources.home_recent
import simpmusic.composeapp.generated.resources.home_search
import simpmusic.composeapp.generated.resources.list_play

// Added for Musiquita: Home built from the listener's own music. See MusiquitaHomeViewModel.

private const val TILE_PLAYLISTS = 4

private val HomeSection.title: StringResource
    get() =
        when (this) {
            HomeSection.FLOW -> Res.string.flow_flow
            HomeSection.INSPIRED -> Res.string.home_inspired
            HomeSection.DAILY -> Res.string.home_daily
            HomeSection.RECENT -> Res.string.home_recent
            HomeSection.MOST_PLAYED -> Res.string.home_most_played
            HomeSection.FORGOTTEN -> Res.string.home_forgotten
            HomeSection.NEW_RELEASES -> Res.string.home_new_releases
            HomeSection.ALBUMS -> Res.string.home_albums
            HomeSection.PLAYLISTS -> Res.string.home_playlists
            HomeSection.ARTISTS -> Res.string.home_artists
        }

private val SongEntity.artistLine: String
    get() = artistName.orEmpty().connectArtists()

@Composable
fun MusiquitaHomeScreen(
    onScrolling: (onTop: Boolean) -> Unit = {},
    navController: NavController,
    viewModel: MusiquitaHomeViewModel = koinViewModel(),
    sharedViewModel: SharedViewModel = koinInject(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sections by viewModel.sections.collectAsStateWithLifecycle()
    val nowPlaying by sharedViewModel.nowPlayingState.collectAsStateWithLifecycle()
    val reloadDestination by sharedViewModel.reloadDestination.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    val isScrollingUp by listState.isScrollingUp()
    val atTop by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 } }
    val hazeState = rememberHazeState()
    val backdrop = rememberPageBackdrop()
    var headerHeight by remember { mutableIntStateOf(0) }

    var menuSong by remember { mutableStateOf<SongEntity?>(null) }
    var customizing by remember { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    val playingId = nowPlaying?.songEntity?.videoId
    LaunchedEffect(playingId) {
        if (playingId == null) return@LaunchedEffect
        // The play is written a moment after the song starts.
        delay(2_000)
        viewModel.refresh(keepMixes = true)
    }
    LaunchedEffect(atTop, isScrollingUp) { onScrolling(atTop || isScrollingUp) }
    LaunchedEffect(reloadDestination) {
        if (reloadDestination == HomeDestination::class) {
            listState.animateScrollToItem(0)
            viewModel.refresh()
            sharedViewModel.reloadDestinationDone()
        }
    }

    val openMenu: (SongEntity) -> Unit = { menuSong = it }
    val starting by viewModel.starting.collectAsStateWithLifecycle()
    val stationOn by viewModel.stationOn.collectAsStateWithLifecycle()
    val favorites = stringResource(Res.string.home_favorites)

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier =
                Modifier
                    .fillMaxSize()
                    .then(if (LocalLiquidGlassEnabled.current) Modifier.layerBackdrop(backdrop) else Modifier)
                    .hazeSource(hazeState),
            contentPadding = PaddingValues(top = with(LocalDensity.current) { headerHeight.toDp() } + 8.dp),
        ) {
            item(key = "room") { SalaBanner(navController) }
            item(key = "devices") { DeviceOffer() }
            item(key = "desktop") { DesktopWelcome(navController) }
            if (state.loaded && state.isEmpty) {
                item(key = "empty") { EmptyHome(onSearch = { navController.navigate(SearchDestination) }) }
                item(key = HomeSection.FLOW.id) {
                    FlowShelf(starting, stationOn, viewModel::playMood, viewModel::playStyle, stylesFirst = true)
                }
            } else if (state.loaded) {
                // With nothing downloaded its tile says nothing, and one more playlist takes its place.
                val tilePlaylists = if (state.downloadedCount > 0) TILE_PLAYLISTS else TILE_PLAYLISTS + 1
                item(key = "tiles") {
                    QuickTiles(
                        liked = state.likedCount,
                        downloaded = state.downloadedCount,
                        playlists = state.playlists.take(tilePlaylists),
                        navController = navController,
                        onPlayFavorites = { viewModel.shuffleFavorites(favorites) },
                        onPlay = viewModel::playLocal,
                    )
                }
                sections.filter { it.visible }.forEach { setting ->
                    val section = setting.section
                    when (section) {
                        HomeSection.FLOW -> {
                            item(key = section.id) { FlowShelf(starting, stationOn, viewModel::playMood, viewModel::playStyle) }
                        }

                        HomeSection.INSPIRED -> {
                            if (state.inspiring.isNotEmpty()) {
                                item(key = section.id) { InspiredShelf(state.inspiring, playingId, viewModel::playMix, openMenu) }
                            }
                        }

                        HomeSection.DAILY -> {
                            if (state.daily.isNotEmpty()) {
                                item(key = section.id) { DailyShelf(state.daily, starting, stationOn, viewModel::playDaily) }
                            }
                        }

                        HomeSection.RECENT -> {
                            if (state.recent.isNotEmpty()) {
                                item(key = section.id) { PlaceShelf(section, state.recent, navController, viewModel::playAlbum) }
                            }
                        }

                        HomeSection.MOST_PLAYED -> {
                            if (state.mostPlayed.isNotEmpty()) {
                                item(key = section.id) {
                                    RankedShelf(
                                        section = section,
                                        songs = state.mostPlayed,
                                        onMenu = openMenu,
                                        onPlay = viewModel::playMix,
                                        onPlayAll = viewModel::play,
                                        onSeeAll = { navController.openCollection(LibraryDynamicPlaylistType.MostPlayed) },
                                    )
                                }
                            }
                        }

                        HomeSection.FORGOTTEN -> {
                            if (state.forgotten.isNotEmpty()) {
                                item(key = section.id) {
                                    SongShelf(section, state.forgotten, openMenu, viewModel::playMix, viewModel::play)
                                }
                            }
                        }

                        HomeSection.NEW_RELEASES -> {
                            if (state.newReleases.isNotEmpty()) {
                                item(key = section.id) {
                                    AlbumShelf(section, state.newReleases, navController, viewModel::playAlbum) {
                                        navController.navigate(NotificationDestination)
                                    }
                                }
                            }
                        }

                        HomeSection.ALBUMS -> {
                            if (state.albums.isNotEmpty()) {
                                item(key = section.id) { AlbumShelf(section, state.albums, navController, viewModel::playAlbum) }
                            }
                        }

                        HomeSection.PLAYLISTS -> {
                            // The first ones are already in the tiles.
                            val rest = state.playlists.drop(tilePlaylists)
                            if (rest.isNotEmpty()) {
                                item(key = section.id) { PlaylistShelf(section, rest, navController, viewModel::playLocal) }
                            }
                        }

                        HomeSection.ARTISTS -> {
                            if (state.artists.isNotEmpty()) {
                                item(key = section.id) {
                                    ArtistShelf(section, state.artists, navController) {
                                        navController.openCollection(LibraryDynamicPlaylistType.Followed)
                                    }
                                }
                            }
                        }
                    }
                }
                item(key = "customize") { CustomizeButton(onClick = { customizing = true }) }
            }
            item(key = "end") { EndOfPage(withoutCredit = true) }
        }
        VerticalScrollBar(listState)

        HeaderBlur(!(atTop), with(LocalDensity.current) { headerHeight.toDp() }, hazeState, backdrop)
        Row(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .onSizeChanged { headerHeight = it.height }
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = SHELF_EDGE, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(greeting()),
                style = typo().titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (getPlatform() == Platform.Desktop && isWide) SearchPill { navController.navigate(SearchDestination) }
            Spacer(Modifier.width(8.dp))
            CreateActions(
                backdrop = backdrop,
                navController = navController,
                onSettings = { navController.navigate(SettingsDestination) },
            )
        }
    }

    menuSong?.let { song ->
        NowPlayingBottomSheet(
            onDismiss = { menuSong = null },
            navController = navController,
            song = song,
        )
    }
    if (customizing) {
        CustomizeSheet(
            sections = sections,
            onChange = viewModel::setSections,
            onDismiss = { customizing = false },
        )
    }
}

/** On a computer the search is one click away from Home, as a field at the top. */
@Composable
private fun SearchPill(onClick: () -> Unit) {
    Row(
        modifier =
            Modifier
                .width(320.dp)
                .height(44.dp)
                .flatCard(CircleShape)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(SimpIcons.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            stringResource(Res.string.home_search),
            style = typo().bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun NavController.openCollection(type: LibraryDynamicPlaylistType) =
    navigate(LibraryDynamicPlaylistDestination(type = type.toStringParams()))

@Composable
private fun greeting(): StringResource {
    val hour = remember { now().hour }
    return when (hour) {
        in 6..12 -> Res.string.good_morning
        in 13..17 -> Res.string.good_afternoon
        in 18..23 -> Res.string.good_evening
        else -> Res.string.good_night
    }
}

@Composable
private fun QuickTiles(
    liked: Int,
    downloaded: Int,
    playlists: List<LocalPlaylistEntity>,
    navController: NavController,
    onPlayFavorites: () -> Unit,
    onPlay: (LocalPlaylistEntity) -> Unit,
) {
    val tiles =
        buildList<@Composable (Modifier) -> Unit> {
            add { modifier ->
                IconTile(modifier, SimpIcons.Favorite, stringResource(Res.string.home_favorites), liked, onPlayFavorites.takeIf { liked > 0 }) {
                    navController.openCollection(LibraryDynamicPlaylistType.Favorite)
                }
            }
            if (downloaded > 0) {
                add { modifier ->
                    IconTile(modifier, SimpIcons.Download, stringResource(Res.string.home_downloads), downloaded) {
                        navController.openCollection(LibraryDynamicPlaylistType.Downloaded)
                    }
                }
            }
            playlists.forEach { playlist ->
                add { modifier ->
                    Tile(
                        modifier = modifier,
                        title = playlist.title,
                        count = null,
                        onClick = { navController.navigate(LocalPlaylistDestination(playlist.id)) },
                        onPlay = { onPlay(playlist) }.takeIf { !playlist.tracks.isNullOrEmpty() },
                    ) {
                        ShelfCover(playlist.thumbnail, playlistHolder(playlist.title, 56.dp), Modifier.size(56.dp))
                    }
                }
            }
        }
    Column(
        modifier = Modifier.padding(horizontal = SHELF_EDGE),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // A computer's window has room for more of them side by side.
        val across =
            when {
                getPlatform() != Platform.Desktop -> 2
                tiles.size == 4 -> 4
                else -> 3
            }
        tiles.chunked(across).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { it(Modifier.weight(1f)) }
                repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun IconTile(
    modifier: Modifier,
    icon: ImageVector,
    title: String,
    count: Int,
    onPlay: (() -> Unit)? = null,
    onClick: () -> Unit,
) = Tile(modifier, title, count, onClick, onPlay) {
    Box(
        modifier = Modifier.size(56.dp).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
private fun Tile(
    modifier: Modifier,
    title: String,
    count: Int?,
    onClick: () -> Unit,
    onPlay: (() -> Unit)?,
    picture: @Composable () -> Unit,
) {
    Row(
        modifier =
            modifier
                .height(56.dp)
                .flatCard(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        picture()
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(
                text = title,
                style = typo().titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (count == null) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (count != null) {
                Text(text = count.toString(), style = typo().bodySmall, maxLines = 1)
            }
        }
        // Two of them share a phone's width, and there the name comes first.
        if (onPlay != null && isWide) {
            IconButton(onClick = onPlay) {
                Icon(SimpIcons.PlayArrow, contentDescription = stringResource(Res.string.list_play), tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun SongShelf(
    section: HomeSection,
    songs: List<SongEntity>,
    onMenu: (SongEntity) -> Unit,
    onPlay: (SongEntity) -> Unit,
    onPlayAll: (List<SongEntity>, String) -> Unit,
) {
    val title = stringResource(section.title)
    val row = rememberLazyListState()
    Column {
        ShelfHeader(title, onPlay = { onPlayAll(songs, title) }, scroll = row)
        LazyRow(
            state = row,
            contentPadding = PaddingValues(horizontal = SHELF_EDGE),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(songs, key = { it.videoId }) { song ->
                ShelfCard(
                    width = 140.dp,
                    title = song.title,
                    subtitle = song.artistLine,
                    cover = song.thumbnails,
                    onClick = { onPlay(song) },
                    onLongClick = { onMenu(song) },
                )
            }
        }
    }
}

/** Three rows of numbered songs that scroll sideways. */
@Composable
private fun RankedShelf(
    section: HomeSection,
    songs: List<SongEntity>,
    onMenu: (SongEntity) -> Unit,
    onPlay: (SongEntity) -> Unit,
    onPlayAll: (List<SongEntity>, String) -> Unit,
    onSeeAll: () -> Unit,
) {
    val title = stringResource(section.title)
    val rows = minOf(3, songs.size)
    val grid = rememberLazyGridState()
    Column {
        ShelfHeader(title, onPlay = { onPlayAll(songs, title) }, onSeeAll = onSeeAll, scroll = grid)
        LazyHorizontalGrid(
            rows = GridCells.Fixed(rows),
            state = grid,
            modifier = Modifier.fillMaxWidth().height(64.dp * rows),
            contentPadding = PaddingValues(horizontal = SHELF_EDGE),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(songs, key = { _, song -> song.videoId }) { index, song ->
                Row(
                    modifier =
                        Modifier
                            .width(288.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .combinedClickable(
                                onClick = { onPlay(song) },
                                onLongClick = { onMenu(song) },
                            ).onRightClick { onMenu(song) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${index + 1}",
                        style = typo().titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.width(32.dp),
                    )
                    ShelfCover(song.thumbnails, rememberHolderPainter(square = true), Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)))
                    Column(Modifier.padding(start = 12.dp)) {
                        TitleText(song.title)
                        SubtitleText(song.artistLine)
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumShelf(
    section: HomeSection,
    albums: List<HomeAlbum>,
    navController: NavController,
    onPlay: (browseId: String, title: String) -> Unit,
    onSeeAll: (() -> Unit)? = null,
) {
    val row = rememberLazyListState()
    Column {
        ShelfHeader(stringResource(section.title), onSeeAll = onSeeAll, scroll = row)
        LazyRow(
            state = row,
            contentPadding = PaddingValues(horizontal = SHELF_EDGE),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(albums, key = { it.browseId }) { album ->
                ShelfCard(
                    width = 152.dp,
                    title = album.title,
                    subtitle = listOf(album.artist, album.year).filter { it.isNotBlank() }.joinToString(" · "),
                    cover = album.cover,
                    onClick = { navController.navigate(AlbumDestination(browseId = album.browseId)) },
                    onPlay = { onPlay(album.browseId, album.title) },
                )
            }
        }
    }
}

/** Albums, playlists and artists opened not long ago, artists in circles. */
@Composable
private fun PlaceShelf(
    section: HomeSection,
    places: List<HomePlace>,
    navController: NavController,
    onPlayAlbum: (browseId: String, title: String) -> Unit,
) {
    val row = rememberLazyListState()
    Column {
        ShelfHeader(stringResource(section.title), scroll = row)
        LazyRow(
            state = row,
            contentPadding = PaddingValues(horizontal = SHELF_EDGE),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(places, key = { "${it.kind}${it.id}" }) { place ->
                val isArtist = place.kind == HomePlaceKind.ARTIST
                ShelfCard(
                    width = 140.dp,
                    title = place.title,
                    subtitle = place.subtitle.orEmpty(),
                    cover = place.picture,
                    holder = if (place.kind == HomePlaceKind.PLAYLIST) playlistHolder(place.title, 140.dp) else rememberHolderPainter(square = true),
                    shape = if (isArtist) CircleShape else RoundedCornerShape(12.dp),
                    centered = isArtist,
                    onClick = {
                        navController.navigate(
                            when (place.kind) {
                                HomePlaceKind.ALBUM -> AlbumDestination(browseId = place.id)
                                HomePlaceKind.PLAYLIST -> PlaylistDestination(playlistId = place.id)
                                HomePlaceKind.ARTIST -> ArtistDestination(channelId = place.id)
                            },
                        )
                    },
                    onPlay = { onPlayAlbum(place.id, place.title) }.takeIf { place.kind == HomePlaceKind.ALBUM },
                )
            }
        }
    }
}

@Composable
private fun PlaylistShelf(
    section: HomeSection,
    playlists: List<LocalPlaylistEntity>,
    navController: NavController,
    onPlay: (LocalPlaylistEntity) -> Unit,
) {
    val row = rememberLazyListState()
    Column {
        ShelfHeader(stringResource(section.title), scroll = row)
        LazyRow(
            state = row,
            contentPadding = PaddingValues(horizontal = SHELF_EDGE),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(playlists, key = { it.id }) { playlist ->
                ShelfCard(
                    width = 140.dp,
                    title = playlist.title,
                    subtitle = null,
                    cover = playlist.thumbnail,
                    holder = playlistHolder(playlist.title, 140.dp),
                    onClick = { navController.navigate(LocalPlaylistDestination(playlist.id)) },
                    onPlay = { onPlay(playlist) },
                )
            }
        }
    }
}

@Composable
private fun ArtistShelf(
    section: HomeSection,
    artists: List<HomeArtist>,
    navController: NavController,
    onSeeAll: () -> Unit,
) {
    val row = rememberLazyListState()
    Column {
        ShelfHeader(stringResource(section.title), onSeeAll = onSeeAll, scroll = row)
        LazyRow(
            state = row,
            contentPadding = PaddingValues(horizontal = SHELF_EDGE),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(artists, key = { it.channelId }) { artist ->
                ShelfCard(
                    width = 104.dp,
                    title = artist.name,
                    subtitle = null,
                    cover = artist.picture,
                    shape = CircleShape,
                    centered = true,
                    onClick = { navController.navigate(ArtistDestination(channelId = artist.channelId)) },
                )
            }
        }
    }
}

@Composable
private fun EmptyHome(onSearch: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.home_empty_title),
            style = typo().titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(Res.string.home_empty_description),
            style = typo().bodyMedium,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onSearch) {
            Text(stringResource(Res.string.home_empty_action), color = LocalContentColor.current)
        }
    }
}

@Composable
private fun CustomizeButton(onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(top = 32.dp), contentAlignment = Alignment.Center) {
        Row(
            modifier =
                Modifier
                    .flatCard(CircleShape)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(SimpIcons.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(Res.string.home_customize),
                style = typo().titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomizeSheet(
    sections: List<HomeSectionSetting>,
    onChange: (List<HomeSectionSetting>) -> Unit,
    onDismiss: () -> Unit,
) {
    // Edited here and saved on every change, so a quick second tap never builds on the old order.
    var edited by remember { mutableStateOf(sections) }

    fun save(changed: List<HomeSectionSetting>) {
        edited = changed
        onChange(changed)
    }

    fun move(
        from: Int,
        to: Int,
    ) = save(edited.toMutableList().apply { add(to, removeAt(from)) })

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.Transparent,
        contentColor = Color.Transparent,
        dragHandle = null,
        scrimColor = Color.Black.copy(alpha = .5f),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        SheetSurface {
            Column(Modifier.padding(bottom = 8.dp)) {
                SheetHandle()
                Text(
                    text = stringResource(Res.string.home_customize),
                    style = typo().titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp).padding(top = 8.dp),
                )
                Text(
                    text = stringResource(Res.string.home_customize_description),
                    style = typo().bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp),
                )
                edited.forEachIndexed { index, setting ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(setting.section.title),
                            style = typo().titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        MoveButton(up = true, enabled = index > 0) { move(index, index - 1) }
                        MoveButton(up = false, enabled = index < edited.lastIndex) { move(index, index + 1) }
                        Switch(
                            checked = setting.visible,
                            onCheckedChange = { visible ->
                                save(edited.map { if (it.section == setting.section) it.copy(visible = visible) else it })
                            },
                        )
                    }
                }
                EndOfModalBottomSheet()
            }
        }
    }
}

@Composable
private fun MoveButton(
    up: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            SimpIcons.KeyboardArrowDown,
            contentDescription = stringResource(if (up) Res.string.home_move_up else Res.string.home_move_down),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.3f),
            modifier = Modifier.rotate(if (up) 180f else 0f),
        )
    }
}
