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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.util.lerp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.maxrave.common.Config.MAIN_PLAYER
import com.maxrave.domain.mediaservice.handler.RepeatState
import com.maxrave.simpmusic.expect.ui.MediaPlayerView
import com.maxrave.simpmusic.expect.ui.MediaPlayerViewWithSubtitle
import com.maxrave.simpmusic.extension.LeftToRight
import com.maxrave.simpmusic.ui.component.rememberHolderPainter
import com.maxrave.simpmusic.ui.icon.Fullscreen
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.icon.Subtitles
import com.maxrave.simpmusic.ui.icon.SubtitlesOff
import com.maxrave.simpmusic.ui.screen.player.content.NowPlayingContentActions
import com.maxrave.simpmusic.ui.screen.player.content.NowPlayingContentState
import com.maxrave.simpmusic.ui.theme.typo
import org.jetbrains.compose.resources.stringResource
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.player_subtitles
import simpmusic.composeapp.generated.resources.player_video_fullscreen

private val COVER_CORNER = 18.dp
private val SMALL_COVER_CORNER = 9.dp

/**
 * The covers of the queue, one page each; swiping changes song. The very same pager is what shrinks
 * into the header ([shrink] goes 0 → 1), so it is never taken off the page: the player's own logic
 * follows the pager's position and must not find it missing.
 */
@Composable
internal fun JoseoCoverPager(
    state: NowPlayingContentState,
    actions: NowPlayingContentActions,
    coverSize: Dp,
    // How much smaller the cover is drawn once shrunk, to keep its corners round at that size.
    smallScale: Float,
    shrink: State<Float>,
    atRest: Boolean,
    onTap: () -> Unit,
    tapLabel: String,
    modifier: Modifier = Modifier,
    // Beside other things lined up with it, the cover keeps its size while paused.
    breathes: Boolean = true,
) = LeftToRight {
    HorizontalPager(
        state = state.artworkPagerState,
        modifier = modifier,
        beyondViewportPageCount = 1,
        userScrollEnabled = atRest && state.controllerState.repeatState !is RepeatState.One && state.artworkQueue.isNotEmpty(),
        key = { page -> "joseoCover_${state.artworkQueue.getOrNull(page)?.videoId.orEmpty()}_$page" },
    ) { page ->
        val current = page == state.currentOrderIndex || state.artworkQueue.isEmpty()
        val showsMedia = current && atRest && state.hasMovingPicture()
        // The cover breathes: a little smaller while paused.
        val breath by animateFloatAsState(
            targetValue = if (!breathes || state.controllerState.isPlaying || showsMedia || !current) 1f else PAUSED_SCALE,
            animationSpec = spring(dampingRatio = 0.7f, stiffness = 240f),
            label = "joseoCoverBreath",
        )
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(
                modifier =
                    Modifier
                        .size(coverSize)
                        .graphicsLayer {
                            val scale = lerp(breath, 1f, shrink.value)
                            scaleX = scale
                            scaleY = scale
                            shadowElevation = 18.dp.toPx() * (1f - shrink.value)
                            shape = RoundedCornerShape(lerp(COVER_CORNER, SMALL_COVER_CORNER / smallScale, shrink.value))
                            clip = true
                        }.quietClick(tapLabel, onTap),
            ) {
                Cover(url = if (current) state.screenData.thumbnailURL else state.artworkQueue.getOrNull(page)?.thumbnails?.maxByOrNull { it.width * it.height }?.url)
                if (showsMedia) MovingPicture(state, actions)
            }
        }
    }
}

@Composable
private fun Cover(url: String?) {
    // Some videos have no picture of the largest size.
    var shown by remember(url) { mutableStateOf(url) }
    AsyncImage(
        model =
            ImageRequest
                .Builder(LocalPlatformContext.current)
                .data(shown)
                .diskCachePolicy(CachePolicy.ENABLED)
                .diskCacheKey(shown)
                .crossfade(300)
                .build(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        placeholder = rememberHolderPainter(),
        error = rememberHolderPainter(),
        onError = {
            val fallback = shown?.replace("maxresdefault", "hqdefault")
            if (fallback != null && fallback != shown) shown = fallback
        },
        modifier = Modifier.fillMaxSize(),
    )
}

private fun NowPlayingContentState.playsVideo(): Boolean = screenData.canvasData == null && screenData.isVideo && shouldShowVideo

private fun NowPlayingContentState.hasMovingPicture(): Boolean = screenData.canvasData != null || playsVideo()

/** An animated cover or a video, played in the cover's own frame: the page around it does not change. */
@Composable
private fun MovingPicture(
    state: NowPlayingContentState,
    actions: NowPlayingContentActions,
) {
    val canvas = state.screenData.canvasData
    if (canvas != null) {
        if (canvas.isVideo) {
            MediaPlayerView(url = canvas.url, cropToBounds = true, modifier = Modifier.fillMaxSize())
        } else {
            Cover(url = canvas.url)
        }
        return
    }
    var subtitles by rememberSaveable { mutableStateOf(true) }
    var showButtons by remember { mutableStateOf(true) }
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black).clickable(role = Role.Button) { showButtons = !showButtons },
        contentAlignment = Alignment.Center,
    ) {
        MediaPlayerViewWithSubtitle(
            playerName = MAIN_PLAYER,
            modifier = Modifier.fillMaxWidth(),
            shouldShowSubtitle = subtitles,
            shouldScaleDownSubtitle = true,
            timelineState = state.timelineState,
            lyricsData = state.screenData.lyricsData?.lyrics,
            translatedLyricsData = state.screenData.lyricsData?.translatedLyrics?.first,
            isInPipMode = state.isInPipMode,
            mainTextStyle = typo().bodyLarge,
            translatedTextStyle = typo().bodyMedium,
        )
        Crossfade(targetState = showButtons, label = "joseoVideoButtons") { shown ->
            if (shown) {
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(COVER_CORNER))) {
                    JoseoToolButton(
                        icon = SimpIcons.Fullscreen,
                        label = stringResource(Res.string.player_video_fullscreen),
                        onClick = actions.onEnterFullscreenVideo,
                        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                    )
                    if (state.screenData.lyricsData != null) {
                        JoseoToolButton(
                            icon = if (subtitles) SimpIcons.SubtitlesOff else SimpIcons.Subtitles,
                            label = stringResource(Res.string.player_subtitles),
                            onClick = { subtitles = !subtitles },
                            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                        )
                    }
                }
            }
        }
    }
}

private const val PAUSED_SCALE = 0.9f
