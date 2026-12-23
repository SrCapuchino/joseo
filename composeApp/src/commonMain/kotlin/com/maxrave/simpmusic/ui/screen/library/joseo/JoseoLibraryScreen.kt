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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.maxrave.common.LibraryChipType
import com.maxrave.domain.data.entities.SongEntity
import com.maxrave.domain.utils.LocalResource
import com.maxrave.simpmusic.Platform
import com.maxrave.simpmusic.expect.ui.DesktopMiniPlayerClearance
import com.maxrave.simpmusic.expect.ui.PlatformBackHandler
import com.maxrave.simpmusic.expect.ui.VerticalScrollBar
import com.maxrave.simpmusic.expect.ui.layerBackdrop
import com.maxrave.simpmusic.expect.ui.rememberBackdrop
import com.maxrave.simpmusic.extension.isScrollingUp
import com.maxrave.simpmusic.extension.mouseDragScroll
import com.maxrave.simpmusic.extension.ultraThinBarStyle
import com.maxrave.simpmusic.getPlatform
import com.maxrave.simpmusic.ui.component.AddToPlaylistModalBottomSheet
import com.maxrave.simpmusic.ui.component.Chip
import com.maxrave.simpmusic.ui.component.CreateActions
import com.maxrave.simpmusic.ui.component.EndOfPage
import com.maxrave.simpmusic.ui.component.GridLibraryPlaylist
import com.maxrave.simpmusic.ui.component.LibraryItem
import com.maxrave.simpmusic.ui.component.LibraryItemState
import com.maxrave.simpmusic.ui.component.LibraryItemType
import com.maxrave.simpmusic.ui.component.SearchTextField
import com.maxrave.simpmusic.ui.component.joseo.SHELF_EDGE
import com.maxrave.simpmusic.ui.component.selection.SelectedSongsBottomSheet
import com.maxrave.simpmusic.ui.component.selection.SongSelectionTopAppBar
import com.maxrave.simpmusic.ui.component.selection.rememberSongSelectionState
import com.maxrave.simpmusic.ui.icon.Insights
import com.maxrave.simpmusic.ui.icon.Search
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.icon.Sort
import com.maxrave.simpmusic.ui.navigation.destination.home.AnalyticsDestination
import com.maxrave.simpmusic.ui.navigation.destination.home.SettingsDestination
import com.maxrave.simpmusic.ui.navigation.destination.library.LibraryDestination
import com.maxrave.simpmusic.ui.navigation.destination.library.LibraryDynamicPlaylistDestination
import com.maxrave.simpmusic.ui.theme.LocalLiquidGlassEnabled
import com.maxrave.simpmusic.ui.theme.typo
import com.maxrave.simpmusic.viewModel.LibrarySidebarViewModel
import com.maxrave.simpmusic.viewModel.LibraryViewModel
import com.maxrave.simpmusic.viewModel.SharedViewModel
import com.maxrave.simpmusic.viewModel.SongSelectionViewModel
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.library
import simpmusic.composeapp.generated.resources.library_by_date
import simpmusic.composeapp.generated.resources.library_by_name
import simpmusic.composeapp.generated.resources.library_empty
import simpmusic.composeapp.generated.resources.library_find
import simpmusic.composeapp.generated.resources.no_YouTube_playlists
import simpmusic.composeapp.generated.resources.search_nothing
import simpmusic.composeapp.generated.resources.your_statistics
import simpmusic.composeapp.generated.resources.your_youtube_playlists

// Added for Joseo: Library, in place of SimpMusic's LibraryScreen (kept unused, so updates merge). One
// list of everything the listener keeps, with chips that narrow it, instead of a page per kind.

@Composable
fun JoseoLibraryScreen(
    innerPadding: PaddingValues,
    navController: NavController,
    onScrolling: (onTop: Boolean) -> Unit = {},
    viewModel: LibraryViewModel = koinViewModel(),
    listViewModel: LibrarySidebarViewModel = koinViewModel(),
    sharedViewModel: SharedViewModel = koinInject(),
) {
    val overview by viewModel.libraryOverview.collectAsStateWithLifecycle()
    val cached by viewModel.cachedPreview.collectAsStateWithLifecycle()
    val tracking by viewModel.localTrackingEnabled.collectAsStateWithLifecycle(initialValue = false)
    val downloadedLists by viewModel.downloadedPlaylist.collectAsStateWithLifecycle()
    val recentlyAdded by viewModel.recentlyAdded.collectAsStateWithLifecycle()
    val canvasSongs by viewModel.listCanvasSong.collectAsStateWithLifecycle()
    val youTubePlaylists by viewModel.youTubePlaylist.collectAsStateWithLifecycle()
    val playingId by viewModel.nowPlayingVideoId.collectAsStateWithLifecycle()
    val items by listViewModel.items.collectAsStateWithLifecycle()
    val playingQueue by listViewModel.playingQueueId.collectAsStateWithLifecycle()

    var filter by rememberSaveable { mutableStateOf(LibraryFilter.ALL) }
    // YouTube's own playlists, shown only while the listener is bringing some over.
    var fromYouTube by rememberSaveable { mutableStateOf(false) }
    var byName by rememberSaveable { mutableStateOf(false) }
    var finding by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    val downloaded = remember(downloadedLists) { downloadedLists.data.orEmpty().mapNotNull { it.toLibraryItem() } }
    val shown = remember(items, downloaded, filter, byName, query) { libraryList(items, downloaded, filter, byName, query) }

    val listState = rememberLazyListState()
    val scrollingUp by listState.isScrollingUp()
    val atTop by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 } }
    val selection = rememberSongSelectionState()
    val selectionViewModel: SongSelectionViewModel = koinViewModel()
    var selectionSheet by rememberSaveable { mutableStateOf(false) }
    var selectionToPlaylist by rememberSaveable { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        listViewModel.refresh()
        viewModel.getDownloadedPlaylist()
        if (getPlatform() == Platform.Android) viewModel.refreshCachedPreview()
        onPauseOrDispose { }
    }
    LaunchedEffect(filter, playingId) {
        if (filter == LibraryFilter.RECENT) {
            viewModel.getRecentlyAdded()
            viewModel.getCanvasSong()
        }
    }
    LaunchedEffect(fromYouTube) { if (fromYouTube && youTubePlaylists.data.isNullOrEmpty()) viewModel.getYouTubePlaylist() }
    LaunchedEffect(atTop, scrollingUp) { onScrolling(atTop || scrollingUp) }

    // A page asked for from elsewhere: a deep link, the end of an import, Create › From YouTube Music.
    val request by sharedViewModel.libraryTabRequest.collectAsStateWithLifecycle()
    LaunchedEffect(request) {
        val tab = request ?: return@LaunchedEffect
        fromYouTube = tab == LibraryChipType.YOUTUBE_MUSIC_PLAYLIST
        filter =
            when (tab) {
                LibraryChipType.LOCAL_PLAYLIST, LibraryChipType.FAVORITE_PLAYLIST -> LibraryFilter.PLAYLISTS
                LibraryChipType.DOWNLOADED_PLAYLIST -> LibraryFilter.DOWNLOADED
                LibraryChipType.FAVORITE_PODCAST -> LibraryFilter.PODCASTS
                else -> LibraryFilter.ALL
            }
        listViewModel.refresh()
        sharedViewModel.requestLibraryTab(null)
    }
    val reload by sharedViewModel.reloadDestination.collectAsStateWithLifecycle()
    LaunchedEffect(reload) {
        if (reload == LibraryDestination::class) {
            listState.animateScrollToItem(0)
            sharedViewModel.reloadDestinationDone()
        }
    }

    val stopFinding = {
        finding = false
        query = ""
    }
    PlatformBackHandler(enabled = (filter != LibraryFilter.ALL || fromYouTube) && !selection.isActive) {
        filter = LibraryFilter.ALL
        fromYouTube = false
    }
    PlatformBackHandler(enabled = finding, onBack = stopFinding)

    val hazeState = rememberHazeState()
    val backdrop = rememberBackdrop(MaterialTheme.colorScheme.background)
    var barHeight by remember { mutableIntStateOf(0) }
    val top = with(LocalDensity.current) { barHeight.toDp() }

    Box(Modifier.fillMaxSize()) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .then(if (LocalLiquidGlassEnabled.current) Modifier.layerBackdrop(backdrop) else Modifier)
                    .hazeSource(hazeState),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (fromYouTube) {
                GridLibraryPlaylist(
                    navController,
                    PaddingValues(top = top, bottom = innerPadding.calculateBottomPadding()),
                    youTubePlaylists,
                    emptyText = Res.string.no_YouTube_playlists,
                    onScrolling = onScrolling,
                ) { viewModel.getYouTubePlaylist() }
            } else {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 900.dp).fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(top = top, bottom = innerPadding.calculateBottomPadding()),
                ) {
                    if (filter == LibraryFilter.ALL && query.isBlank()) {
                        item(key = "collections") {
                            LibraryCollections(overview, cached) { type ->
                                navController.navigate(LibraryDynamicPlaylistDestination(type = type.toStringParams()))
                            }
                        }
                    }
                    if (filter == LibraryFilter.RECENT) {
                        if (!canvasSongs.data.isNullOrEmpty()) {
                            item(key = "canvas") {
                                LibraryItem(
                                    state = LibraryItemState(LibraryItemType.CanvasSong, canvasSongs.data.orEmpty(), canvasSongs is LocalResource.Loading),
                                    navController = navController,
                                )
                            }
                        }
                        item(key = "recent") {
                            LibraryItem(
                                state =
                                    LibraryItemState(
                                        LibraryItemType.RecentlyAdded(playingVideoId = playingId),
                                        recentlyAdded.data.orEmpty(),
                                        recentlyAdded is LocalResource.Loading,
                                    ),
                                navController = navController,
                                selectionState = selection,
                            )
                        }
                    } else {
                        if (shown.isNotEmpty()) item(key = "order") { OrderButton(byName) { byName = !byName } }
                        items(shown, key = { it.key }) { item ->
                            LibraryListRow(
                                item = item,
                                playing = item.queueId != null && item.queueId.removePrefix("VL") == playingQueue,
                                modifier = Modifier.animateItem(),
                            ) { navController.navigate(item.destination) }
                        }
                        if (shown.isEmpty()) {
                            item(key = "empty") {
                                Text(
                                    text = if (query.isBlank()) stringResource(Res.string.library_empty) else stringResource(Res.string.search_nothing, query),
                                    style = typo().bodyMedium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 48.dp),
                                )
                            }
                        }
                    }
                    item(key = "end") { EndOfPage(withoutCredit = true) }
                }
                VerticalScrollBar(listState, Modifier.padding(top = top, bottom = DesktopMiniPlayerClearance))
            }
        }

        Column(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .then(if (atTop && !fromYouTube) Modifier else Modifier.hazeBlur(HazeInput.Sources(hazeState), ultraThinBarStyle()))
                    .onSizeChanged { barHeight = it.height }
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = SHELF_EDGE),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.library),
                    style = typo().titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { if (finding) stopFinding() else finding = true }) {
                    Icon(SimpIcons.Search, stringResource(Res.string.library_find), tint = MaterialTheme.colorScheme.onBackground)
                }
                if (tracking) {
                    IconButton(onClick = { navController.navigate(AnalyticsDestination) }) {
                        Icon(SimpIcons.Insights, stringResource(Res.string.your_statistics), tint = MaterialTheme.colorScheme.onBackground)
                    }
                }
                CreateActions(backdrop = backdrop, navController = navController, onSettings = { navController.navigate(SettingsDestination) })
            }
            AnimatedVisibility(visible = finding) {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                SearchTextField(
                    query = query,
                    onQueryChange = {
                        query = it
                        fromYouTube = false
                        if (filter == LibraryFilter.RECENT) filter = LibraryFilter.ALL
                    },
                    placeholder = stringResource(Res.string.library_find),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = SHELF_EDGE).padding(top = 8.dp).focusRequester(focus),
                    shape = RoundedCornerShape(16.dp),
                )
            }
            AnimatedVisibility(visible = selection.isActive) {
                SongSelectionTopAppBar(
                    state = selection,
                    windowInsets = WindowInsets(0),
                    onSelectAll = { selection.toggleSelectAll(recentlyAdded.data.orEmpty().filterIsInstance<SongEntity>().map { it.videoId }) },
                    onOpenActions = { selectionSheet = true },
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                )
            }
            val chips = rememberScrollState()
            Row(
                modifier = Modifier.mouseDragScroll(chips).horizontalScroll(chips).padding(top = 8.dp).padding(horizontal = SHELF_EDGE),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (fromYouTube) {
                    Chip(isSelected = true, text = stringResource(Res.string.your_youtube_playlists), backdrop = backdrop) {}
                }
                shownFilters(items, downloaded, filter).forEach { option ->
                    Chip(isSelected = option == filter && !fromYouTube, text = stringResource(option.title), backdrop = backdrop) {
                        selection.exit()
                        fromYouTube = false
                        filter = option
                    }
                }
            }
        }
    }

    if (selectionSheet) {
        val picked = selection.selected.toList()
        val run: ((List<String>) -> Unit) -> Unit = { action ->
            action(picked)
            selection.exit()
        }
        SelectedSongsBottomSheet(
            count = picked.size,
            onDismiss = { selectionSheet = false },
            onPlayNext = { run(selectionViewModel::playNext) },
            onAddToQueue = { run(selectionViewModel::addToQueue) },
            onAddToPlaylist = { selectionToPlaylist = true },
            onDownload = { run(selectionViewModel::download) },
            onAddToFavorite = { run(selectionViewModel::addToFavorite) },
        )
    }
    if (selectionToPlaylist) {
        val picked = selection.selected.toList()
        val playlists by selectionViewModel.listLocalPlaylist.collectAsStateWithLifecycle()
        AddToPlaylistModalBottomSheet(
            isBottomSheetVisible = true,
            listLocalPlaylist = playlists,
            listYouTubePlaylist = emptyList(),
            onDismiss = { selectionToPlaylist = false },
            onClick = { playlist ->
                selectionViewModel.addToPlaylist(playlist.id, picked)
                selection.exit()
            },
            onYTPlaylistClick = {},
        )
    }
}

/** Says how the list is ordered; a tap changes it. */
@Composable
internal fun OrderButton(
    byName: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .padding(start = 8.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp)
                .heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(SimpIcons.Sort, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.size(8.dp))
        Text(
            text = stringResource(if (byName) Res.string.library_by_name else Res.string.library_by_date),
            style = typo().bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
