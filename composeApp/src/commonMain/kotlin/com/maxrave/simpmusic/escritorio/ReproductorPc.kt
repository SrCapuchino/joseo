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

package com.maxrave.simpmusic.escritorio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.maxrave.domain.mediaservice.handler.RepeatState
import com.maxrave.simpmusic.expect.toggleMiniPlayer
import com.maxrave.simpmusic.extension.LeftToRight
import com.maxrave.simpmusic.extension.elapsedLabel
import com.maxrave.simpmusic.extension.lengthLabel
import com.maxrave.simpmusic.ui.component.HeartCheckBox
import com.maxrave.simpmusic.ui.component.NowPlayingBottomSheet
import com.maxrave.simpmusic.ui.tips.TipLayer
import com.maxrave.simpmusic.ui.component.ValueSlider
import com.maxrave.simpmusic.ui.component.rememberHolderPainter
import com.maxrave.simpmusic.ui.icon.Headphones
import com.maxrave.simpmusic.ui.icon.KeyboardArrowDown
import com.maxrave.simpmusic.ui.icon.Lyrics
import com.maxrave.simpmusic.ui.icon.MoreVert
import com.maxrave.simpmusic.ui.icon.OpenInFull
import com.maxrave.simpmusic.ui.icon.Pause
import com.maxrave.simpmusic.ui.icon.PictureInPictureAlt
import com.maxrave.simpmusic.ui.icon.PlayArrow
import com.maxrave.simpmusic.ui.icon.QueueMusic
import com.maxrave.simpmusic.ui.icon.Repeat
import com.maxrave.simpmusic.ui.icon.RepeatOne
import com.maxrave.simpmusic.ui.icon.Shuffle
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.icon.SkipNext
import com.maxrave.simpmusic.ui.icon.SkipPrevious
import com.maxrave.simpmusic.ui.icon.VolumeDown
import com.maxrave.simpmusic.ui.icon.VolumeOff
import com.maxrave.simpmusic.ui.icon.VolumeUp
import com.maxrave.simpmusic.ui.navigation.destination.list.ArtistDestination
import com.maxrave.simpmusic.ui.screen.player.NowPlayingScreenContent
import com.maxrave.simpmusic.ui.screen.player.content.applemusic.AudioOutputSheetHost
import com.maxrave.simpmusic.ui.theme.ForceDarkContent
import com.maxrave.simpmusic.ui.theme.typo
import com.maxrave.simpmusic.utils.atScreenPace
import com.maxrave.simpmusic.viewModel.SharedViewModel
import com.maxrave.simpmusic.viewModel.UIEvent
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.stringResource
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.lyrics
import simpmusic.composeapp.generated.resources.more
import simpmusic.composeapp.generated.resources.pc_bar_empty
import simpmusic.composeapp.generated.resources.pc_mini_window
import simpmusic.composeapp.generated.resources.pc_mute
import simpmusic.composeapp.generated.resources.pc_open_player
import simpmusic.composeapp.generated.resources.player_artist
import simpmusic.composeapp.generated.resources.player_close
import simpmusic.composeapp.generated.resources.player_next
import simpmusic.composeapp.generated.resources.player_output
import simpmusic.composeapp.generated.resources.player_pause
import simpmusic.composeapp.generated.resources.player_play
import simpmusic.composeapp.generated.resources.player_previous
import simpmusic.composeapp.generated.resources.player_repeat
import simpmusic.composeapp.generated.resources.queue
import simpmusic.composeapp.generated.resources.shuffle

/** What the window gives up at the bottom for the player bar, its gap to the panels included. */
val DesktopPlayerBarSpace = 92.dp
private val BAR_HEIGHT = 84.dp
private val SIDE_MARGIN = 8.dp

enum class DesktopPlayerTab { LYRICS, QUEUE }

/** What the big player shows beside the cover; the bar's buttons and the page's tabs both set it. */
object DesktopPlayerPage {
    var tab by mutableStateOf(DesktopPlayerTab.LYRICS)

    /** What Esc does while the page is open. */
    var onEscape: (() -> Unit)? = null
}

/**
 * The computer's player: a bar that never leaves the foot of the window, and the page with the big
 * cover that slides up over everything above it.
 */
@Composable
fun BoxScope.DesktopPlayer(
    navController: NavController,
    sharedViewModel: SharedViewModel,
    barColor: Color,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
) {
    DisposableEffect(open) {
        DesktopPlayerPage.onEscape = if (open) ({ onOpenChange(false) }) else null
        onDispose { DesktopPlayerPage.onEscape = null }
    }
    AnimatedVisibility(
        visible = open,
        enter = fadeIn(tween(220)) + slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it / 10 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it / 10 },
        modifier = Modifier.fillMaxSize().padding(bottom = DesktopPlayerBarSpace),
    ) {
        Box(
            Modifier
                .padding(start = SIDE_MARGIN, top = SIDE_MARGIN, end = SIDE_MARGIN, bottom = SIDE_MARGIN)
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp)),
        ) {
            ForceDarkContent {
                TipLayer(modal = false) {
                    NowPlayingScreenContent(
                        navController = navController,
                        sharedViewModel = sharedViewModel,
                        isExpanded = true,
                        dismissIcon = SimpIcons.KeyboardArrowDown,
                    ) { onOpenChange(false) }
                }
            }
        }
    }
    PlayerBar(
        navController = navController,
        sharedViewModel = sharedViewModel,
        open = open,
        onOpenChange = onOpenChange,
        modifier =
            Modifier
                .align(Alignment.BottomCenter)
                .padding(start = SIDE_MARGIN, end = SIDE_MARGIN, bottom = SIDE_MARGIN)
                .fillMaxWidth()
                .height(BAR_HEIGHT)
                .clip(RoundedCornerShape(12.dp))
                .background(barColor),
    )
}

@Composable
private fun PlayerBar(
    navController: NavController,
    sharedViewModel: SharedViewModel,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    modifier: Modifier,
) {
    val screen by sharedViewModel.nowPlayingScreenData.collectAsStateWithLifecycle()
    val nowPlaying by sharedViewModel.nowPlayingState.collectAsStateWithLifecycle()
    val control by sharedViewModel.controllerState.collectAsStateWithLifecycle()
    val castState by sharedViewModel.castState.collectAsStateWithLifecycle()
    var showOutputs by rememberSaveable { mutableStateOf(false) }
    var showMore by rememberSaveable { mutableStateOf(false) }
    val hasSong = nowPlaying?.mediaItem?.mediaId?.isNotBlank() == true && screen.nowPlayingTitle.isNotBlank()
    val show = { tab: DesktopPlayerTab ->
        if (open && DesktopPlayerPage.tab == tab) {
            onOpenChange(false)
        } else {
            DesktopPlayerPage.tab = tab
            onOpenChange(true)
        }
    }

    Row(modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        // Three parts, the outer two alike, so the transport sits on the middle of the window.
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            if (hasSong) {
                BarCover(screen.thumbnailURL, open) { onOpenChange(!open) }
                Spacer(Modifier.width(12.dp))
                BarTexts(
                    title = screen.nowPlayingTitle,
                    artist = screen.artistName,
                    onTitle = { onOpenChange(!open) },
                    onArtist = {
                        val channel = nowPlaying?.songEntity?.artistId?.firstOrNull()?.takeIf { it.isNotEmpty() } ?: screen.songInfoData?.authorId
                        if (channel != null) navController.navigate(ArtistDestination(channelId = channel))
                    },
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                    HeartCheckBox(checked = control.isLiked, size = 30) { sharedViewModel.onUIEvent(UIEvent.ToggleLike) }
                }
                BarButton(SimpIcons.MoreVert, stringResource(Res.string.more)) { showMore = true }
            } else {
                Text(
                    text = stringResource(Res.string.pc_bar_empty),
                    style = typo().bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        LeftToRight {
            Column(
                Modifier.weight(1.35f).widthIn(max = 680.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BarTransport(sharedViewModel, hasSong)
                BarSeek(sharedViewModel, hasSong)
            }
        }
        Spacer(Modifier.width(16.dp))
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            BarButton(
                SimpIcons.Lyrics,
                stringResource(Res.string.lyrics),
                on = open && DesktopPlayerPage.tab == DesktopPlayerTab.LYRICS,
                enabled = hasSong,
            ) { show(DesktopPlayerTab.LYRICS) }
            BarButton(
                SimpIcons.QueueMusic,
                stringResource(Res.string.queue),
                on = open && DesktopPlayerPage.tab == DesktopPlayerTab.QUEUE,
                enabled = hasSong,
            ) { show(DesktopPlayerTab.QUEUE) }
            BarButton(SimpIcons.Headphones, stringResource(Res.string.player_output)) { showOutputs = true }
            BarButton(SimpIcons.PictureInPictureAlt, stringResource(Res.string.pc_mini_window), enabled = hasSong) { toggleMiniPlayer() }
            BarVolume(control.volume) { sharedViewModel.onUIEvent(UIEvent.UpdateVolume(it)) }
        }
    }

    if (showOutputs) AudioOutputSheetHost(castState = castState, onDismiss = { showOutputs = false })
    if (showMore) {
        NowPlayingBottomSheet(
            onDismiss = { showMore = false },
            navController = navController,
            onNavigateToOtherScreen = { showMore = false },
            song = null,
            setSleepTimerEnable = true,
            changeLyricsSourcesEnable = true,
        )
    }
}

@Composable
private fun BarCover(
    url: String?,
    open: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val label = stringResource(if (open) Res.string.player_close else Res.string.pc_open_player)
    Box(
        Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            placeholder = rememberHolderPainter(),
            error = rememberHolderPainter(),
            modifier = Modifier.fillMaxSize(),
        )
        AnimatedVisibility(hovered, enter = fadeIn(tween(120)), exit = fadeOut(tween(120))) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) {
                Icon(
                    if (open) SimpIcons.KeyboardArrowDown else SimpIcons.OpenInFull,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(if (open) 28.dp else 20.dp),
                )
            }
        }
    }
}

@Composable
private fun BarTexts(
    title: String,
    artist: String,
    onTitle: () -> Unit,
    onArtist: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier) {
        Text(
            text = title,
            style = typo().titleSmall,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clickable(interactionSource = null, indication = null, onClick = onTitle),
        )
        Spacer(Modifier.height(2.dp))
        val interaction = remember { MutableInteractionSource() }
        val hovered by interaction.collectIsHoveredAsState()
        Text(
            text = artist,
            style = typo().bodySmall,
            color = if (hovered) colors.onSurface else colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier.clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClickLabel = stringResource(Res.string.player_artist),
                    onClick = onArtist,
                ),
        )
    }
}

@Composable
private fun BarTransport(
    sharedViewModel: SharedViewModel,
    enabled: Boolean,
) {
    val control by sharedViewModel.controllerState.collectAsStateWithLifecycle()
    val loading by remember { sharedViewModel.timeline.map { it.loading }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = sharedViewModel.timeline.value.loading)
    val repeat = control.repeatState
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        BarButton(SimpIcons.Shuffle, stringResource(Res.string.shuffle), on = control.isShuffle, enabled = enabled) {
            sharedViewModel.onUIEvent(UIEvent.Shuffle)
        }
        BarButton(
            SimpIcons.SkipPrevious,
            stringResource(Res.string.player_previous),
            enabled = enabled && control.isPreviousAvailable,
            iconSize = 28.dp,
            strong = true,
        ) { sharedViewModel.onUIEvent(UIEvent.Previous) }
        PlayButton(playing = control.isPlaying, loading = enabled && loading, enabled = enabled) {
            sharedViewModel.onUIEvent(UIEvent.PlayPause)
        }
        BarButton(
            SimpIcons.SkipNext,
            stringResource(Res.string.player_next),
            enabled = enabled && control.isNextAvailable,
            iconSize = 28.dp,
            strong = true,
        ) { sharedViewModel.onUIEvent(UIEvent.Next) }
        BarButton(
            if (repeat is RepeatState.One) SimpIcons.RepeatOne else SimpIcons.Repeat,
            stringResource(Res.string.player_repeat),
            on = repeat !is RepeatState.None,
            enabled = enabled,
        ) { sharedViewModel.onUIEvent(UIEvent.Repeat) }
    }
}

@Composable
private fun PlayButton(
    playing: Boolean,
    loading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(if (playing) Res.string.player_pause else Res.string.player_play)
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(44.dp), color = colors.primary, trackColor = Color.Transparent, strokeWidth = 2.dp)
        }
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(colors.onSurface.copy(alpha = if (enabled) 1f else 0.3f))
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(playing, label = "barPlay") { isPlaying ->
                Icon(
                    if (isPlaying) SimpIcons.Pause else SimpIcons.PlayArrow,
                    contentDescription = null,
                    tint = colors.surface,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

// On its own: only this part has anything new to draw while a song plays.
@Composable
private fun BarSeek(
    sharedViewModel: SharedViewModel,
    enabled: Boolean,
) {
    val timeline by remember { sharedViewModel.timeline.atScreenPace() }
        .collectAsStateWithLifecycle(initialValue = sharedViewModel.timeline.value)
    var dragged by remember { mutableStateOf<Float?>(null) }
    val played = if (timeline.total > 0L) (timeline.current.toFloat() / timeline.total).coerceIn(0f, 1f) else 0f
    val shown = if (enabled) dragged ?: played else 0f
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BarTime(if (enabled) timeline.elapsedLabel(shown) else "", TextAlign.End)
        ThinSlider(
            value = shown,
            enabled = enabled && timeline.total > 0L && !timeline.isLive,
            onChange = { dragged = it },
            onDone = {
                dragged?.let { sharedViewModel.onUIEvent(UIEvent.UpdateProgress(it * 100f)) }
                dragged = null
            },
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
        )
        BarTime(if (enabled) timeline.lengthLabel() else "", TextAlign.Start)
    }
}

@Composable
private fun BarTime(
    text: String,
    align: TextAlign,
) {
    Text(
        text = text,
        style = typo().bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
        maxLines = 1,
        modifier = Modifier.widthIn(min = 40.dp),
    )
}

@Composable
private fun RowScope.BarVolume(
    volume: Float,
    onVolume: (Float) -> Unit,
) {
    var before by remember { mutableFloatStateOf(if (volume > 0f) volume else 1f) }
    LaunchedEffect(volume) { if (volume > 0f) before = volume }
    BarButton(
        when {
            volume <= 0f -> SimpIcons.VolumeOff
            volume < 0.5f -> SimpIcons.VolumeDown
            else -> SimpIcons.VolumeUp
        },
        stringResource(Res.string.pc_mute),
    ) { onVolume(if (volume > 0f) 0f else before.coerceIn(0.1f, 1f)) }
    // Heard while it moves, which is how one finds the right level.
    ThinSlider(value = volume.coerceIn(0f, 1f), enabled = true, onChange = onVolume, onDone = {}, modifier = Modifier.weight(1f, fill = false).widthIn(max = 110.dp))
}

/** A line that grows, takes the accent and shows its knob when the pointer comes near. */
@Composable
private fun ThinSlider(
    value: Float,
    enabled: Boolean,
    onChange: (Float) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val held by interaction.collectIsDraggedAsState()
    val active = enabled && (hovered || held)
    val thickness by animateDpAsState(if (active) 6.dp else 4.dp, label = "barSlider")
    val knob by animateDpAsState(if (active) 14.dp else 0.dp, label = "barKnob")
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        ValueSlider(
            value = value,
            onValueChange = { if (enabled) onChange(it) },
            onValueChangeFinished = onDone,
            interactionSource = interaction,
            thumb = {
                // The slider keeps the knob's room at both ends, so its size never changes, only what is drawn.
                Box(Modifier.size(14.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(knob).background(colors.onSurface, CircleShape))
                }
            },
            track = {
                Box(Modifier.fillMaxWidth().height(thickness).clip(CircleShape).background(colors.onSurface.copy(alpha = 0.18f))) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(value.coerceIn(0f, 1f))
                            .background(if (active) colors.primary else colors.onSurface, CircleShape),
                    )
                }
            },
            modifier = modifier.height(18.dp),
        )
    }
}

/** An icon that says its name when the pointer rests on it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BarButton(
    icon: ImageVector,
    label: String,
    on: Boolean = false,
    enabled: Boolean = true,
    iconSize: Dp = 22.dp,
    strong: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(label, color = colors.inverseOnSurface, style = typo().bodySmall) } },
        state = rememberTooltipState(),
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint =
                    when {
                        !enabled -> colors.onSurface.copy(alpha = 0.3f)
                        on -> colors.primary
                        strong || hovered -> colors.onSurface
                        else -> colors.onSurfaceVariant
                    },
                modifier = Modifier.size(iconSize),
            )
            if (on) Box(Modifier.offset(y = 15.dp).size(4.dp).background(colors.primary, CircleShape))
        }
    }
}
