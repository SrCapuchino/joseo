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

package com.maxrave.simpmusic.ui.screen.player.content.joseo

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maxrave.simpmusic.Platform
import com.maxrave.simpmusic.expect.ui.PlatformBackHandler
import com.maxrave.simpmusic.getPlatform
import com.maxrave.simpmusic.ui.component.joseo.playerGlass
import com.maxrave.simpmusic.ui.component.hasTiming
import com.maxrave.simpmusic.ui.icon.GraphicEq
import com.maxrave.simpmusic.ui.icon.Headphones
import com.maxrave.simpmusic.ui.icon.Info
import com.maxrave.simpmusic.ui.icon.Lyrics
import com.maxrave.simpmusic.ui.icon.MoreVert
import com.maxrave.simpmusic.ui.icon.PlaylistAdd
import com.maxrave.simpmusic.ui.icon.QueueMusic
import com.maxrave.simpmusic.ui.icon.Sensors
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.screen.player.content.NowPlayingContentActions
import com.maxrave.simpmusic.ui.screen.player.content.NowPlayingContentState
import com.maxrave.simpmusic.ui.screen.player.content.applemusic.AppleMusicLyricStrip
import com.maxrave.simpmusic.ui.screen.player.content.applemusic.AppleMusicQueueView
import com.maxrave.simpmusic.ui.screen.player.content.applemusic.AppleMusicTypography
import com.maxrave.simpmusic.ui.screen.player.content.applemusic.AppleMusicView
import com.maxrave.simpmusic.ui.screen.player.content.applemusic.AudioOutputSheetHost
import com.maxrave.simpmusic.ui.screen.player.content.AppleMusicArtworkBackdrop
import com.maxrave.simpmusic.ui.screen.player.content.applemusic.rememberAppleMusicTypography
import com.maxrave.simpmusic.ui.theme.seed
import com.maxrave.simpmusic.ui.theme.typo
import com.maxrave.simpmusic.queue.SongMix
import com.maxrave.simpmusic.sala.Sala
import com.maxrave.simpmusic.sala.SalaPlayerQueue
import com.maxrave.simpmusic.sala.SalaState
import com.maxrave.simpmusic.viewModel.SharedViewModel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.add_to_a_playlist
import simpmusic.composeapp.generated.resources.lyrics
import simpmusic.composeapp.generated.resources.more
import simpmusic.composeapp.generated.resources.now_playing
import simpmusic.composeapp.generated.resources.player_close
import simpmusic.composeapp.generated.resources.player_info
import simpmusic.composeapp.generated.resources.player_lyrics_none
import simpmusic.composeapp.generated.resources.player_lyrics_open
import simpmusic.composeapp.generated.resources.player_lyrics_searching
import simpmusic.composeapp.generated.resources.player_mix_failed
import simpmusic.composeapp.generated.resources.player_mix_hint
import simpmusic.composeapp.generated.resources.player_mix_ready
import simpmusic.composeapp.generated.resources.player_mix_starting
import simpmusic.composeapp.generated.resources.player_output
import simpmusic.composeapp.generated.resources.player_playing_from
import simpmusic.composeapp.generated.resources.player_playing_mix
import simpmusic.composeapp.generated.resources.player_show_cover
import simpmusic.composeapp.generated.resources.queue
import simpmusic.composeapp.generated.resources.radio
import simpmusic.composeapp.generated.resources.start_radio

/** What `now_playing_style` stores for this player, the one Joseo opens with. */
const val NOW_PLAYING_STYLE_JOSEO = "JOSEO"

internal enum class JoseoPlayerTab { COVER, LYRICS, QUEUE }

private val SMALL_COVER = 52.dp
private val PANEL_GUTTER = 20.dp
private val COMPACT_HEADER_HEIGHT = 64.dp
private val PAGE_GUTTER = 24.dp

/**
 * Joseo's player: one page that never scrolls. The cover is the page; Lyrics and Queue open over it
 * while the cover shrinks into the top-left corner, and the controls stay where they were. Tapping the
 * cover goes to the lyrics, tapping the small one comes back.
 */
@Composable
fun NowPlayingContentJoseo(
    state: NowPlayingContentState,
    actions: NowPlayingContentActions,
) {
    val sharedViewModel: SharedViewModel = koinInject()
    val songMix: SongMix = koinInject()
    val room by koinInject<Sala>().state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var mixing by remember { mutableStateOf(false) }
    var tab by rememberSaveable {
        // Someone who was reading lyrics finds them open again; a queue is only a visit.
        mutableStateOf(if (sharedViewModel.lastPlayerViewTab.value == JoseoPlayerTab.LYRICS.name) JoseoPlayerTab.LYRICS else JoseoPlayerTab.COVER)
    }
    LaunchedEffect(tab) {
        // The value is shared with the Apple Music style, which calls its own cover page MAIN.
        sharedViewModel.setLastPlayerViewTab(if (tab == JoseoPlayerTab.LYRICS) tab.name else AppleMusicView.MAIN.name)
    }
    LaunchedEffect(Unit) { actions.onToolbarVisibilityChange(false) }
    PlatformBackHandler(enabled = tab != JoseoPlayerTab.COVER) { tab = JoseoPlayerTab.COVER }

    val radio = stringResource(Res.string.radio)
    val mixReady = stringResource(Res.string.player_mix_ready)
    val mixFailed = stringResource(Res.string.player_mix_failed)
    val startMix = {
        if (!mixing) {
            mixing = true
            scope.launch {
                val done =
                    try {
                        songMix.fromPlaying { "\"$it\" $radio" }
                    } finally {
                        mixing = false
                    }
                sharedViewModel.makeToast(if (done) mixReady else mixFailed)
            }
        }
        Unit
    }
    if (getPlatform() == Platform.Desktop) {
        JoseoDesktopPage(state, actions, onStartMix = startMix, mixing = mixing, room = room)
        return
    }
    JoseoPlayerPage(state = state, actions = actions, tab = tab, onSelectTab = { tab = it }, onStartMix = startMix, mixing = mixing, room = room)
}

/** The page itself, with no view model behind it. */
@Composable
internal fun JoseoPlayerPage(
    state: NowPlayingContentState,
    actions: NowPlayingContentActions,
    tab: JoseoPlayerTab,
    onSelectTab: (JoseoPlayerTab) -> Unit,
    onStartMix: () -> Unit,
    mixing: Boolean = false,
    room: SalaState = SalaState(),
    // Desktop's player capsule carries the transport for every style.
    showTransport: Boolean = getPlatform() != Platform.Desktop,
) {
    val typography = rememberAppleMusicTypography()
    val coverColor = joseoCoverColor(state)
    val colors = rememberJoseoColors(coverColor)
    var showOutputs by rememberSaveable { mutableStateOf(false) }

    val queueTop = @Composable { MixButton(mixing, onStartMix) }
    val toggleTab = { picked: JoseoPlayerTab -> onSelectTab(if (tab == picked) JoseoPlayerTab.COVER else picked) }

    val bottom = @Composable { modifier: Modifier ->
        Column(modifier = modifier) {
            if (showTransport) {
                JoseoPlaybackControls(state, actions, typography, colors)
                Spacer(Modifier.height(14.dp))
            }
            JoseoActionBar {
                JoseoActionButton(SimpIcons.Lyrics, stringResource(Res.string.lyrics), colors, tab == JoseoPlayerTab.LYRICS, isTab = true) {
                    toggleTab(JoseoPlayerTab.LYRICS)
                }
                JoseoActionButton(SimpIcons.QueueMusic, stringResource(Res.string.queue), colors, tab == JoseoPlayerTab.QUEUE, isTab = true) {
                    toggleTab(JoseoPlayerTab.QUEUE)
                }
                JoseoActionButton(SimpIcons.Headphones, stringResource(Res.string.player_output), colors) { showOutputs = true }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AppleMusicArtworkBackdrop(state = state, actions = actions, seedColor = coverColor, animate = tab != JoseoPlayerTab.COVER)
        BoxWithConstraints(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            val wide = maxWidth > maxHeight && maxWidth >= 560.dp
            if (wide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    JoseoStage(state, actions, typography, colors, tab, onSelectTab, queueTop, room, showTitle = false, modifier = Modifier.weight(1f).fillMaxHeight())
                    Column(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(end = PAGE_GUTTER, bottom = 12.dp),
                    ) {
                        JoseoTopBar(state, actions)
                        JoseoTitleBlock(state, actions, Modifier.padding(top = 4.dp, bottom = 8.dp))
                        bottom(Modifier)
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    JoseoTopBar(state, actions, Modifier.padding(horizontal = 8.dp))
                    JoseoStage(state, actions, typography, colors, tab, onSelectTab, queueTop, room, showTitle = true, modifier = Modifier.weight(1f).fillMaxWidth())
                    bottom(Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 8.dp, bottom = 12.dp))
                }
            }
        }
    }

    if (showOutputs) AudioOutputSheetHost(castState = state.castState, onDismiss = { showOutputs = false })
}

internal fun joseoCoverColor(state: NowPlayingContentState): Color = state.startColor.value.let { if (it == Color.Black) seed else it }

@Composable
internal fun rememberJoseoColors(coverColor: Color): JoseoPlayerColors =
    remember(coverColor) {
        JoseoPlayerColors(accent = lerp(coverColor, Color.White, 0.75f), onAccent = lerp(coverColor, Color.Black, 0.6f))
    }

@Composable
internal fun JoseoTopBar(
    state: NowPlayingContentState,
    actions: NowPlayingContentActions,
    modifier: Modifier = Modifier,
) {
    val source = state.screenData.playlistName
    Row(modifier = modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
        JoseoIconButton(state.dismissIcon, stringResource(Res.string.player_close), actions.onDismiss, iconSize = 28.dp)
        // The same room on both sides, so the text is centred on the page and not between the buttons.
        Spacer(Modifier.width(48.dp))
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text =
                    stringResource(
                        when {
                            source.isBlank() -> Res.string.now_playing
                            state.screenData.isRadioQueue -> Res.string.player_playing_mix
                            else -> Res.string.player_playing_from
                        },
                    ),
                style = typo().bodySmall.copy(color = JoseoSecondaryText),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (source.isNotBlank()) {
                Text(
                    text = source,
                    style = typo().labelMedium.copy(color = Color.White),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
        JoseoIconButton(SimpIcons.Info, stringResource(Res.string.player_info), actions.onShowInfo, iconSize = 22.dp, tint = JoseoSecondaryText)
        JoseoIconButton(SimpIcons.MoreVert, stringResource(Res.string.more), actions.onShowMoreSheet, iconSize = 24.dp)
    }
}

@Composable
internal fun JoseoTitleBlock(
    state: NowPlayingContentState,
    actions: NowPlayingContentActions,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        JoseoTrackTexts(state, actions, compact = false, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        JoseoIconButton(SimpIcons.PlaylistAdd, stringResource(Res.string.add_to_a_playlist), actions.onShowAddToPlaylist)
        JoseoLikeButton(state, actions)
    }
}

/** Everything between the top bar and the controls: the cover with its title, or a panel under a small cover. */
@Composable
private fun JoseoStage(
    state: NowPlayingContentState,
    actions: NowPlayingContentActions,
    typography: AppleMusicTypography,
    colors: JoseoPlayerColors,
    tab: JoseoPlayerTab,
    onSelectTab: (JoseoPlayerTab) -> Unit,
    queueTop: @Composable () -> Unit,
    room: SalaState,
    showTitle: Boolean,
    modifier: Modifier = Modifier,
) {
    // No bounce: past its place the small cover would run off the page.
    val shrink =
        animateFloatAsState(
            targetValue = if (tab == JoseoPlayerTab.COVER) 0f else 1f,
            animationSpec = spring(dampingRatio = 1f, stiffness = 420f),
            label = "joseoShrink",
        )
    val panelComposed by remember { derivedStateOf { shrink.value > 0f } }
    val titleComposed by remember { derivedStateOf { shrink.value < 1f } }
    // The panel keeps showing what it showed while it fades away.
    var panel by remember { mutableStateOf(if (tab == JoseoPlayerTab.QUEUE) JoseoPlayerTab.QUEUE else JoseoPlayerTab.LYRICS) }
    if (tab != JoseoPlayerTab.COVER && panel != tab) panel = tab

    BoxWithConstraints(modifier = modifier) {
        // The text grows with the phone's own font size, so the room kept for it does too.
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val textRoom = if (showTitle) 118.dp * fontScale else 0.dp
        val stageHeight = maxHeight
        val stageWidth = maxWidth
        val coverSize = minOf(stageWidth - PAGE_GUTTER * 2, stageHeight - textRoom - 24.dp).coerceAtLeast(96.dp)
        val free = (stageHeight - coverSize - textRoom).coerceAtLeast(0.dp)
        val coverTop = if (showTitle) free * 0.45f else free / 2
        val smallScale = SMALL_COVER / coverSize

        if (panelComposed || tab != JoseoPlayerTab.COVER) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = shrink.value
                            translationY = (1f - shrink.value) * 24.dp.toPx()
                        },
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(COMPACT_HEADER_HEIGHT)
                            .padding(start = PANEL_GUTTER + SMALL_COVER + 12.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    JoseoTrackTexts(state, actions, compact = true, modifier = Modifier.weight(1f))
                    JoseoLikeButton(state, actions)
                }
                Crossfade(targetState = panel, animationSpec = tween(200), label = "joseoPanel", modifier = Modifier.weight(1f).fillMaxWidth()) { shown ->
                    if (shown == JoseoPlayerTab.QUEUE) {
                        JoseoQueuePanel(state, actions, typography, colors, room, queueTop)
                    } else {
                        JoseoLyricsPanel(state, actions)
                    }
                }
            }
        }

        if (showTitle && titleComposed) {
            Column(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height((stageHeight - coverTop - coverSize).coerceAtLeast(0.dp))
                        // Gone in the first half of the move, before the panel's own title is there.
                        .graphicsLayer { alpha = (1f - shrink.value * 2f).coerceIn(0f, 1f) }
                        .padding(horizontal = PAGE_GUTTER),
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                JoseoTitleBlock(state, actions)
                JoseoLyricPill(state, typography) { onSelectTab(JoseoPlayerTab.LYRICS) }
            }
        }

        JoseoCoverPager(
            state = state,
            actions = actions,
            coverSize = coverSize,
            smallScale = smallScale,
            shrink = shrink,
            atRest = tab == JoseoPlayerTab.COVER && !panelComposed,
            onTap = { onSelectTab(if (tab == JoseoPlayerTab.COVER) JoseoPlayerTab.LYRICS else JoseoPlayerTab.COVER) },
            tapLabel = stringResource(if (tab == JoseoPlayerTab.COVER) Res.string.player_lyrics_open else Res.string.player_show_cover),
            modifier =
                Modifier
                    .offset(y = coverTop)
                    .fillMaxWidth()
                    .height(coverSize)
                    .shrinkToCorner(shrink, smallScale, stageWidth.value, coverTop.value + coverSize.value / 2f),
        )
    }
}

/** What is coming: the room's shared queue, or this player's own under [top]. */
@Composable
internal fun JoseoQueuePanel(
    state: NowPlayingContentState,
    actions: NowPlayingContentActions,
    typography: AppleMusicTypography,
    colors: JoseoPlayerColors,
    room: SalaState,
    top: @Composable () -> Unit,
) {
    if (room.active) {
        SalaPlayerQueue(room)
        return
    }
    Column(Modifier.fillMaxSize()) {
        top()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AppleMusicQueueView(
                state = state,
                actions = actions,
                typography = typography,
                viewState = AppleMusicView.QUEUE,
                onSelectView = {},
                activePillContainer = colors.accent,
                activePillContent = colors.onAccent,
                deviceVolumeController = null,
                outputName = null,
                onOpenOutput = {},
                embedded = true,
            )
        }
    }
}

/** On top of the queue, since the queue is what it changes. */
@Composable
internal fun MixButton(
    mixing: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .padding(horizontal = PANEL_GUTTER, vertical = 6.dp)
                .fillMaxWidth()
                .playerGlass(RoundedCornerShape(18.dp))
                .clickable(enabled = !mixing, role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(SimpIcons.Sensors, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(if (mixing) Res.string.player_mix_starting else Res.string.start_radio),
                style = typo().labelMedium.copy(color = Color.White),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(Res.string.player_mix_hint),
                style = typo().bodySmall.copy(color = JoseoSecondaryText),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Moves the whole pager from the middle of the page to the header's corner, scaling it on the way. */
private fun Modifier.shrinkToCorner(
    shrink: State<Float>,
    smallScale: Float,
    stageWidthDp: Float,
    coverCentreYDp: Float,
): Modifier =
    graphicsLayer {
        val p = shrink.value
        val scale = lerp(1f, smallScale, p)
        scaleX = scale
        scaleY = scale
        translationX = p * (PANEL_GUTTER.value + SMALL_COVER.value / 2f - stageWidthDp / 2f) * density
        translationY = p * (COMPACT_HEADER_HEIGHT.value / 2f - coverCentreYDp) * density
    }

/** The line being sung, or what there is instead of it. Always the same height, always opens the lyrics. */
@Composable
private fun JoseoLyricPill(
    state: NowPlayingContentState,
    typography: AppleMusicTypography,
    onClick: () -> Unit,
) {
    val lyricsData = state.screenData.lyricsData
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .playerGlass(shape)
                .clickable(role = Role.Button, onClickLabel = stringResource(Res.string.player_lyrics_open), onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (lyricsData.hasTiming()) {
            AppleMusicLyricStrip(state = state, typography = typography, onClick = onClick, modifier = Modifier.weight(1f))
            Icon(
                imageVector = SimpIcons.Lyrics,
                contentDescription = null,
                tint = JoseoSecondaryText,
                modifier = Modifier.padding(end = 16.dp).size(18.dp),
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (lyricsData == null && !state.screenData.lyricsNotFound) SimpIcons.GraphicEq else SimpIcons.Lyrics,
                    contentDescription = null,
                    tint = JoseoSecondaryText,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text =
                        stringResource(
                            when {
                                lyricsData != null -> Res.string.player_lyrics_open
                                state.screenData.lyricsNotFound -> Res.string.player_lyrics_none
                                else -> Res.string.player_lyrics_searching
                            },
                        ),
                    style = typo().labelMedium.copy(color = JoseoSecondaryText),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
    }
}
