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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.maxrave.common.Config
import com.maxrave.domain.data.entities.SongEntity
import com.maxrave.domain.data.model.intent.GenericIntent
import com.maxrave.domain.data.model.searchResult.songs.SongsResult
import com.maxrave.domain.data.model.searchResult.videos.VideosResult
import com.maxrave.simpmusic.Platform
import com.maxrave.simpmusic.expect.ui.PlatformBackHandler
import com.maxrave.simpmusic.expect.ui.SongRecognitionSheet
import com.maxrave.simpmusic.expect.ui.layerBackdrop
import com.maxrave.simpmusic.sala.SalaBanner
import com.maxrave.simpmusic.ui.component.joseo.HeaderBlur
import com.maxrave.simpmusic.ui.component.joseo.flatCardColour
import com.maxrave.simpmusic.ui.component.joseo.rememberPageBackdrop
import com.maxrave.simpmusic.extension.toAppDeepLinkOrNull
import com.maxrave.simpmusic.getPlatform
import com.maxrave.simpmusic.ui.component.AddToPlaylistModalBottomSheet
import com.maxrave.simpmusic.ui.component.Chip
import com.maxrave.simpmusic.ui.component.NowPlayingBottomSheet
import com.maxrave.simpmusic.ui.component.selection.SelectedSongsBottomSheet
import com.maxrave.simpmusic.ui.component.selection.SongSelectionTopAppBar
import com.maxrave.simpmusic.ui.component.selection.rememberSongSelectionState
import com.maxrave.simpmusic.ui.icon.ArrowBackIosNew
import com.maxrave.simpmusic.ui.icon.Close
import com.maxrave.simpmusic.ui.icon.GraphicEq
import com.maxrave.simpmusic.ui.icon.Search
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.navigation.destination.home.MoodDestination
import com.maxrave.simpmusic.ui.navigation.destination.list.AlbumDestination
import com.maxrave.simpmusic.ui.navigation.destination.list.ArtistDestination
import com.maxrave.simpmusic.ui.navigation.destination.list.LocalPlaylistDestination
import com.maxrave.simpmusic.ui.navigation.destination.list.PlaylistDestination
import com.maxrave.simpmusic.ui.navigation.destination.list.PodcastDestination
import com.maxrave.simpmusic.ui.navigation.destination.search.SearchDestination
import com.maxrave.simpmusic.ui.theme.LocalLiquidGlassEnabled
import com.maxrave.simpmusic.ui.theme.typo
import com.maxrave.simpmusic.ui.tips.FeatureTip
import com.maxrave.simpmusic.viewModel.JoseoSearchViewModel
import com.maxrave.simpmusic.viewModel.SEARCH_CHIPS
import com.maxrave.simpmusic.viewModel.SearchPart
import com.maxrave.simpmusic.viewModel.SearchType
import com.maxrave.simpmusic.viewModel.SearchViewModel
import com.maxrave.simpmusic.viewModel.SharedViewModel
import com.maxrave.simpmusic.viewModel.SongSelectionViewModel
import com.maxrave.simpmusic.viewModel.toStringRes
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.in_search
import simpmusic.composeapp.generated.resources.recognize_song
import simpmusic.composeapp.generated.resources.search_back
import simpmusic.composeapp.generated.resources.search_clear
import simpmusic.composeapp.generated.resources.search_hint

// Added for Joseo: Search, in place of SimpMusic's SearchScreen (kept unused, so updates merge).

private enum class SearchPage { START, HISTORY, SUGGESTIONS, RESULTS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JoseoSearchScreen(
    navController: NavController,
    viewModel: JoseoSearchViewModel = koinInject(),
    // Only for the genres and their covers, which it keeps for the app's lifetime.
    genresViewModel: SearchViewModel = koinInject(),
    sharedViewModel: SharedViewModel = koinInject(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val genres by genresViewModel.moodAndGenres.collectAsStateWithLifecycle()
    val genreCovers by genresViewModel.moodArtwork.collectAsStateWithLifecycle()
    val playingId by viewModel.nowPlayingVideoId.collectAsStateWithLifecycle()

    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var text by rememberSaveable { mutableStateOf(state.query) }
    // The typing pages stay open without the focus, so coming back from an artist finds them as left.
    var typing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!typing) text = state.query }

    val page =
        when {
            typing && text.isBlank() -> SearchPage.HISTORY
            typing -> SearchPage.SUGGESTIONS
            state.query.isNotEmpty() -> SearchPage.RESULTS
            else -> SearchPage.START
        }

    val startState = rememberLazyListState()
    val historyState = rememberLazyListState()
    val suggestionsState = rememberLazyListState()
    val resultsState = rememberLazyListState()
    val pageState =
        when (page) {
            SearchPage.START -> startState
            SearchPage.HISTORY -> historyState
            SearchPage.SUGGESTIONS -> suggestionsState
            SearchPage.RESULTS -> resultsState
        }
    val atTop by remember(pageState) { derivedStateOf { pageState.firstVisibleItemIndex == 0 && pageState.firstVisibleItemScrollOffset == 0 } }

    var menuSong by remember { mutableStateOf<SongEntity?>(null) }
    var recognizing by rememberSaveable { mutableStateOf(false) }
    val selection = rememberSongSelectionState()
    val selectionViewModel: SongSelectionViewModel = koinViewModel()
    var selectionSheet by rememberSaveable { mutableStateOf(false) }
    var selectionToPlaylist by rememberSaveable { mutableStateOf(false) }

    val openField = {
        focusRequester.requestFocus()
        keyboard?.show()
        Unit
    }
    // Leaves the field; what it says goes back to what the results answer.
    val closeField = {
        text = state.query
        typing = false
        focusManager.clearFocus()
        keyboard?.hide()
        Unit
    }
    val search: (String) -> Unit = { query ->
        val link = query.toAppDeepLinkOrNull()
        if (link != null) {
            // A pasted YouTube link opens instead of being searched for.
            closeField()
            sharedViewModel.setIntent(GenericIntent(data = link))
        } else if (query.isNotBlank()) {
            text = query.trim()
            typing = false
            focusManager.clearFocus()
            selection.exit()
            viewModel.search(query)
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    LaunchedEffect(text, typing) { if (typing) viewModel.type(text) }
    LaunchedEffect(state.query, state.type) { resultsState.scrollToItem(0) }
    // Reading the list: the keyboard gets out of the way, the field stays open.
    LaunchedEffect(pageState.isScrollInProgress) { if (typing && pageState.isScrollInProgress) keyboard?.hide() }

    PlatformBackHandler(enabled = page == SearchPage.RESULTS && !selection.isActive) {
        text = ""
        viewModel.clear()
    }
    PlatformBackHandler(enabled = typing, onBack = closeField)

    // simpmusic://recognize (the Quick Settings tile).
    val recognitionRequest by sharedViewModel.songRecognitionRequest.collectAsStateWithLifecycle()
    LaunchedEffect(recognitionRequest) {
        if (recognitionRequest) {
            recognizing = true
            sharedViewModel.requestSongRecognition(false)
        }
    }
    // Tapping Search again while on it goes straight to typing.
    val reloadDestination by sharedViewModel.reloadDestination.collectAsStateWithLifecycle()
    LaunchedEffect(reloadDestination) {
        if (reloadDestination == SearchDestination::class) {
            if (!selection.isActive) openField()
            sharedViewModel.reloadDestinationDone()
        }
    }

    val inSearch = stringResource(Res.string.in_search)
    val queueName = if (state.query.isEmpty()) inSearch else "\"${state.query}\" $inSearch"
    val actions =
        SearchActions(
            onSearch = search,
            onComplete = {
                text = "$it "
                openField()
            },
            onForget = viewModel::forget,
            onForgetAll = viewModel::forgetAll,
            onPlay = {
                keyboard?.hide()
                viewModel.play(it, queueName)
            },
            onPlayVideo = {
                keyboard?.hide()
                viewModel.play(it, queueName, Config.VIDEO_CLICK)
            },
            onSongMenu = {
                keyboard?.hide()
                menuSong = it
            },
            onQueue = { sharedViewModel.addListToQueue(arrayListOf(it)) },
            onArtist = { navController.navigate(ArtistDestination(it)) },
            onAlbum = { navController.navigate(AlbumDestination(it)) },
            onPlaylist = { navController.navigate(PlaylistDestination(it)) },
            onLocalPlaylist = { navController.navigate(LocalPlaylistDestination(it)) },
            onPodcast = { navController.navigate(PodcastDestination(it)) },
            onGenre = { navController.navigate(MoodDestination(it)) },
            onGenreShown = genresViewModel::loadMoodArtwork,
            onShow = {
                selection.exit()
                viewModel.show(it)
            },
            onRetry = viewModel::retry,
        )

    val hazeState = rememberHazeState()
    val backdrop = rememberPageBackdrop()
    var barHeight by remember { mutableIntStateOf(0) }
    val top = with(LocalDensity.current) { barHeight.toDp() }
    val loading = state.parts.values.any { it is SearchPart.Loading }

    Box(Modifier.fillMaxSize()) {
        Crossfade(
            targetState = page,
            modifier =
                Modifier
                    .fillMaxSize()
                    .then(if (LocalLiquidGlassEnabled.current) Modifier.layerBackdrop(backdrop) else Modifier)
                    .hazeSource(hazeState),
            animationSpec = tween(180),
            label = "search page",
        ) { shown ->
            when (shown) {
                SearchPage.START -> SearchStart(state, genres, genreCovers, startState, top, actions)
                SearchPage.HISTORY -> SearchHistoryPage(state.history, historyState, top, actions)
                SearchPage.SUGGESTIONS -> SearchSuggestions(state, suggestionsState, top, actions)
                SearchPage.RESULTS -> {
                    var pulled by remember { mutableStateOf(false) }
                    LaunchedEffect(loading) { if (!loading) pulled = false }
                    val pullState = rememberPullToRefreshState()
                    PullToRefreshBox(
                        isRefreshing = pulled && loading,
                        onRefresh = {
                            pulled = true
                            viewModel.search(state.query)
                        },
                        modifier = Modifier.fillMaxSize(),
                        state = pullState,
                        indicator = {
                            PullToRefreshDefaults.Indicator(
                                state = pullState,
                                isRefreshing = pulled && loading,
                                modifier = Modifier.align(Alignment.TopCenter).padding(top = top),
                            )
                        },
                    ) { SearchResults(state, playingId, selection, resultsState, top, actions) }
                }
            }
        }

        HeaderBlur(!(atTop), top, hazeState, backdrop)
        Column(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .onSizeChanged { barHeight = it.height }
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(vertical = 8.dp),
        ) {
            AnimatedVisibility(visible = selection.isActive) {
                SongSelectionTopAppBar(
                    state = selection,
                    onSelectAll = {
                        val songs = if (state.type == SearchType.ALL) state.overviewSongs() else state.items(state.type)
                        selection.toggleSelectAll(songs.mapNotNull { (it as? SongsResult)?.videoId ?: (it as? VideosResult)?.videoId })
                    },
                    onOpenActions = { selectionSheet = true },
                    containerColor = Color.Transparent,
                    // The column takes the status bar once for everything in it.
                    windowInsets = WindowInsets(0),
                )
            }
            SearchBar(
                inputField = {
                    SearchBarDefaults.InputField(
                        query = text,
                        onQueryChange = { text = it },
                        onSearch = search,
                        expanded = false,
                        onExpandedChange = {},
                        placeholder = {
                            Text(
                                text = stringResource(Res.string.search_hint),
                                style = typo().bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            if (page == SearchPage.START) {
                                Icon(SimpIcons.Search, contentDescription = null)
                            } else {
                                IconButton(
                                    onClick = {
                                        if (typing) {
                                            closeField()
                                        } else {
                                            text = ""
                                            viewModel.clear()
                                        }
                                    },
                                ) {
                                    Icon(SimpIcons.ArrowBackIosNew, contentDescription = stringResource(Res.string.search_back))
                                }
                            }
                        },
                        trailingIcon = {
                            if (text.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        text = ""
                                        openField()
                                    },
                                ) {
                                    Icon(SimpIcons.Close, contentDescription = stringResource(Res.string.search_clear))
                                }
                            } else if (getPlatform() != Platform.Desktop) {
                                FeatureTip("search_recognize") {
                                    IconButton(onClick = { recognizing = true }) {
                                        Icon(SimpIcons.GraphicEq, contentDescription = stringResource(Res.string.recognize_song))
                                    }
                                }
                            }
                        },
                    )
                },
                expanded = false,
                onExpandedChange = {},
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { if (it.hasFocus) typing = true }
                        .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = SearchBarDefaults.colors(containerColor = flatCardColour()),
                windowInsets = WindowInsets(0),
                content = {},
            )
            SalaBanner(navController)
            AnimatedVisibility(visible = page == SearchPage.RESULTS) {
                FeatureTip("search_filters") {
                    Row(
                        modifier =
                            Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(top = 8.dp)
                                .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SEARCH_CHIPS.forEach { type ->
                            Chip(
                                isAnimated = loading,
                                isSelected = type == state.type,
                                text = stringResource(type.toStringRes()),
                                backdrop = backdrop,
                            ) { actions.onShow(type) }
                        }
                    }
                }
            }
        }
    }

    menuSong?.let { song ->
        NowPlayingBottomSheet(onDismiss = { menuSong = null }, navController = navController, song = song)
    }
    if (recognizing) {
        SongRecognitionSheet(onFind = search, onDismiss = { recognizing = false })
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
