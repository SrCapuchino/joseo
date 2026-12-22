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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MarqueeAnimationMode
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.maxrave.domain.mediaservice.handler.RepeatState
import com.maxrave.simpmusic.extension.LeftToRight
import com.maxrave.simpmusic.extension.titleMarquee
import com.maxrave.simpmusic.ui.component.ExplicitBadge
import com.maxrave.simpmusic.ui.component.heartBurst
import com.maxrave.simpmusic.ui.component.rememberHeartBurstState
import com.maxrave.simpmusic.ui.icon.Favorite
import com.maxrave.simpmusic.ui.icon.FavoriteBorder
import com.maxrave.simpmusic.ui.icon.Pause
import com.maxrave.simpmusic.ui.icon.PlayArrow
import com.maxrave.simpmusic.ui.icon.Repeat
import com.maxrave.simpmusic.ui.icon.RepeatOne
import com.maxrave.simpmusic.ui.icon.Shuffle
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.icon.SkipNext
import com.maxrave.simpmusic.ui.icon.SkipPrevious
import com.maxrave.simpmusic.ui.screen.player.content.HandoverHalo
import com.maxrave.simpmusic.ui.screen.player.content.NowPlayingContentActions
import com.maxrave.simpmusic.ui.screen.player.content.NowPlayingContentState
import com.maxrave.simpmusic.ui.screen.player.content.applemusic.AppleMusicThinSlider
import com.maxrave.simpmusic.ui.screen.player.content.applemusic.AppleMusicTimesRow
import com.maxrave.simpmusic.ui.screen.player.content.applemusic.AppleMusicTypography
import com.maxrave.simpmusic.ui.screen.player.content.applemusic.appleMusicPressInflate
import com.maxrave.simpmusic.ui.theme.scaledSp
import com.maxrave.simpmusic.ui.theme.typo
import com.maxrave.simpmusic.viewModel.UIEvent
import org.jetbrains.compose.resources.stringResource
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.like
import simpmusic.composeapp.generated.resources.player_artist
import simpmusic.composeapp.generated.resources.player_next
import simpmusic.composeapp.generated.resources.player_pause
import simpmusic.composeapp.generated.resources.player_play
import simpmusic.composeapp.generated.resources.player_previous
import simpmusic.composeapp.generated.resources.player_repeat
import simpmusic.composeapp.generated.resources.shuffle

/** The page's colours: whites over the artwork, and an accent taken from the cover. */
internal data class JoseoPlayerColors(
    val accent: Color,
    val onAccent: Color,
)

internal val JoseoSecondaryText = Color.White.copy(alpha = 0.72f)
internal val JoseoGlassFill = Color.White.copy(alpha = 0.10f)
internal val JoseoGlassBorder = Color.White.copy(alpha = 0.14f)
private val LikedColor = Color(0xFFFF5C7A)

/** A bare icon in a 48dp target: big enough to hit without looking, and always named for TalkBack. */
@Composable
internal fun JoseoIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    iconSize: Dp = 26.dp,
    tint: Color = Color.White,
    enabled: Boolean = true,
) {
    Box(
        modifier =
            modifier
                .appleMusicPressInflate(1.15f)
                .size(size)
                .clip(CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint.copy(alpha = if (enabled) tint.alpha else 0.35f),
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
internal fun JoseoLikeButton(
    state: NowPlayingContentState,
    actions: NowPlayingContentActions,
) {
    val liked = state.controllerState.isLiked
    val burst = rememberHeartBurstState()
    val label = stringResource(Res.string.like)
    Box(
        modifier =
            Modifier
                .appleMusicPressInflate(1.15f)
                .size(48.dp)
                .heartBurst(burst)
                .clip(CircleShape)
                .toggleable(value = liked, role = Role.Checkbox) {
                    if (!liked) burst.fire()
                    actions.onUIEvent(UIEvent.ToggleLike)
                }.semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(targetState = liked, label = "joseoLike") { isLiked ->
            Icon(
                imageVector = if (isLiked) SimpIcons.Favorite else SimpIcons.FavoriteBorder,
                contentDescription = null,
                tint = if (isLiked) LikedColor else Color.White,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

/** Title and artist; the artist's name opens their page. */
@Composable
internal fun JoseoTrackTexts(
    state: NowPlayingContentState,
    actions: NowPlayingContentActions,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val openArtist = stringResource(Res.string.player_artist)
    Column(modifier = modifier) {
        Text(
            text = state.screenData.nowPlayingTitle,
            style = typo().titleLarge.copy(fontSize = scaledSp(if (compact) 15 else 22), color = Color.White),
            maxLines = 1,
            // The small header sits still: scrolling text beside the lyrics only distracts.
            overflow = TextOverflow.Ellipsis,
            modifier =
                if (compact) {
                    Modifier.fillMaxWidth()
                } else {
                    Modifier.fillMaxWidth().titleMarquee(iterations = Int.MAX_VALUE, animationMode = MarqueeAnimationMode.Immediately)
                },
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClickLabel = openArtist) { actions.onNavigateToArtist() }
                    .padding(vertical = if (compact) 2.dp else 4.dp),
        ) {
            if (state.screenData.isExplicit) ExplicitBadge(modifier = Modifier.size(20.dp).padding(end = 4.dp))
            Text(
                text = state.screenData.artistName,
                style = typo().bodyMedium.copy(fontSize = scaledSp(if (compact) 13 else 16), color = JoseoSecondaryText),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Progress and transport. They stay in the same place whatever the page above them shows. */
@Composable
internal fun JoseoPlaybackControls(
    state: NowPlayingContentState,
    actions: NowPlayingContentActions,
    typography: AppleMusicTypography,
    colors: JoseoPlayerColors,
    modifier: Modifier = Modifier,
) = LeftToRight {
    Column(modifier = modifier.fillMaxWidth()) {
        // A fixed height: the bar swells under the finger and must not push the rest of the page.
        Box(modifier = Modifier.fillMaxWidth().height(24.dp), contentAlignment = Alignment.Center) {
            JoseoSeekBar(state, actions)
        }
        AppleMusicTimesRow(state = state, typography = typography, modifier = Modifier.padding(top = 2.dp))
        Spacer(Modifier.height(6.dp))
        JoseoTransport(state, actions, colors)
    }
}

// On its own, so a moving bar recomposes the bar and nothing beside it.
@Composable
private fun JoseoSeekBar(
    state: NowPlayingContentState,
    actions: NowPlayingContentActions,
) {
    AppleMusicThinSlider(
        value = state.sliderHandover.shown(state.sliderValue / 100f),
        activeColor = Color.White,
        halo = { height ->
            HandoverHalo(state.sliderHandover, fraction = state.sliderValue / 100f, height = height, light = state.crossfadeLight)
        },
        onValueChange = { actions.onSliderChange(it * 100f) },
        onValueChangeFinished = actions.onSliderChangeFinished,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun JoseoTransport(
    state: NowPlayingContentState,
    actions: NowPlayingContentActions,
    colors: JoseoPlayerColors,
) {
    val control = state.controllerState
    val repeat = control.repeatState
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        JoseoModeButton(
            icon = SimpIcons.Shuffle,
            label = stringResource(Res.string.shuffle),
            on = control.isShuffle,
            colors = colors,
        ) { actions.onUIEvent(UIEvent.Shuffle) }
        JoseoIconButton(
            icon = SimpIcons.SkipPrevious,
            label = stringResource(Res.string.player_previous),
            onClick = { actions.onUIEvent(UIEvent.Previous) },
            size = 60.dp,
            iconSize = 42.dp,
            enabled = control.isPreviousAvailable,
        )
        JoseoPlayButton(
            playing = control.isPlaying,
            // The first song of a session takes a few seconds: say so instead of looking stuck.
            loading = state.timelineState.loading && state.videoId != null,
        ) { actions.onUIEvent(UIEvent.PlayPause) }
        JoseoIconButton(
            icon = SimpIcons.SkipNext,
            label = stringResource(Res.string.player_next),
            onClick = { actions.onUIEvent(UIEvent.Next) },
            size = 60.dp,
            iconSize = 42.dp,
            enabled = control.isNextAvailable,
        )
        JoseoModeButton(
            icon = if (repeat is RepeatState.One) SimpIcons.RepeatOne else SimpIcons.Repeat,
            label = stringResource(Res.string.player_repeat),
            on = repeat !is RepeatState.None,
            colors = colors,
        ) { actions.onUIEvent(UIEvent.Repeat) }
    }
}

@Composable
private fun JoseoPlayButton(
    playing: Boolean,
    loading: Boolean,
    onClick: () -> Unit,
) {
    val label = stringResource(if (playing) Res.string.player_pause else Res.string.player_play)
    Box(
        modifier = Modifier.appleMusicPressInflate(1.08f).size(76.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(76.dp), color = Color.White, trackColor = Color.Transparent, strokeWidth = 3.dp)
        }
        Box(
            modifier =
                Modifier
                    .size(66.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(role = Role.Button, onClick = onClick)
                    .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(targetState = playing, label = "joseoPlayPause") { isPlaying ->
                Icon(
                    imageVector = if (isPlaying) SimpIcons.Pause else SimpIcons.PlayArrow,
                    contentDescription = null,
                    tint = Color(0xFF111111),
                    modifier = Modifier.size(40.dp),
                )
            }
        }
    }
}

/** Shuffle and repeat: the colour says it is on, and so does the dot, for those who cannot tell colours. */
@Composable
private fun JoseoModeButton(
    icon: ImageVector,
    label: String,
    on: Boolean,
    colors: JoseoPlayerColors,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .appleMusicPressInflate(1.15f)
                .size(48.dp)
                .clip(CircleShape)
                .toggleable(value = on, role = Role.Switch) { onClick() }
                .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (on) colors.accent else Color.White.copy(alpha = 0.6f),
            modifier = Modifier.size(26.dp),
        )
        if (on) Box(Modifier.offset(y = 18.dp).size(4.dp).background(colors.accent, CircleShape))
    }
}

/** The bar at the foot of the page. Every button carries its name: nobody should have to guess an icon. */
@Composable
internal fun JoseoActionBar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(shape)
                .background(JoseoGlassFill)
                .border(1.dp, JoseoGlassBorder, shape)
                .padding(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
internal fun RowScope.JoseoActionButton(
    icon: ImageVector,
    label: String,
    colors: JoseoPlayerColors,
    active: Boolean = false,
    // Only the buttons that switch the page are tabs; the rest just do something.
    isTab: Boolean = false,
    onClick: () -> Unit,
) {
    val background by animateColorAsState(if (active) colors.accent else colors.accent.copy(alpha = 0f), label = "joseoActionBackground")
    val content by animateColorAsState(if (active) colors.onAccent else Color.White, label = "joseoActionContent")
    val lift by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "joseoActionLift",
    )
    Column(
        modifier =
            Modifier
                .weight(1f)
                .height(54.dp)
                .clip(RoundedCornerShape(19.dp))
                .background(background)
                .clickable(role = if (isTab) Role.Tab else Role.Button, onClick = onClick)
                .semantics { if (isTab) selected = active },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = content, modifier = Modifier.size((22f + lift).dp))
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = typo().bodySmall.copy(fontSize = scaledSp(11.5), color = content, fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A small round button for the tools over the lyrics. */
@Composable
internal fun JoseoToolButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            modifier
                .appleMusicPressInflate(1.12f)
                // 44dp to the finger, 36dp to the eye.
                .size(44.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(36.dp).background(JoseoGlassFill, CircleShape), contentAlignment = Alignment.Center) {
            Icon(imageVector = icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
        }
    }
}

/** A tap area with no ripple, for pictures. */
@Composable
internal fun Modifier.quietClick(
    label: String,
    onClick: () -> Unit,
): Modifier =
    clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClickLabel = label,
        onClick = onClick,
    )
