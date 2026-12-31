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

package com.maxrave.simpmusic.ui.component.joseo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.maxrave.simpmusic.Platform
import com.maxrave.simpmusic.escritorio.onRightClick
import com.maxrave.simpmusic.getPlatform
import com.maxrave.simpmusic.ui.component.rememberHolderPainter
import com.maxrave.simpmusic.ui.icon.ArrowForwardIos
import com.maxrave.simpmusic.ui.icon.GraphicEq
import com.maxrave.simpmusic.ui.icon.KeyboardArrowLeft
import com.maxrave.simpmusic.ui.icon.KeyboardArrowRight
import com.maxrave.simpmusic.ui.icon.MoreVert
import com.maxrave.simpmusic.ui.icon.PlayArrow
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.theme.typo
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.home_scroll_back
import simpmusic.composeapp.generated.resources.home_scroll_more
import simpmusic.composeapp.generated.resources.home_song_options
import simpmusic.composeapp.generated.resources.liked_songs_count
import simpmusic.composeapp.generated.resources.list_play

// Added for Joseo: the pieces of a sideways shelf, shared by Home, Search and the pages after them.

internal val SHELF_EDGE = 16.dp

/** The shelf's name; the whole left side opens its page when it has one. */
@Composable
internal fun ShelfHeader(
    title: String,
    onPlay: (() -> Unit)? = null,
    onSeeAll: (() -> Unit)? = null,
    /** The row below, for a mouse to move it with arrows. */
    scroll: ScrollableState? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = SHELF_EDGE, end = 8.dp, top = 24.dp, bottom = 4.dp).height(44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .then(if (onSeeAll != null) Modifier.clickable(onClick = onSeeAll) else Modifier)
                    .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = typo().titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (onSeeAll != null) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    SimpIcons.ArrowForwardIos,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        // The arrows come and go: whatever is after them stays where it was.
        if (scroll != null) ShelfArrows(scroll)
        trailing?.invoke()
        if (onPlay != null) {
            IconButton(onClick = onPlay) {
                Box(
                    modifier = Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        SimpIcons.PlayArrow,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/** `<` and `>` on a computer, only while the row does not fit: a mouse cannot drag it. */
@Composable
private fun ShelfArrows(scroll: ScrollableState) {
    if (getPlatform() != Platform.Desktop || !(scroll.canScrollBackward || scroll.canScrollForward)) return
    val scope = rememberCoroutineScope()
    val step = with(LocalDensity.current) { 640.dp.toPx() }
    Row(Modifier.padding(horizontal = 8.dp)) {
        listOf(false, true).forEach { forward ->
            val enabled = if (forward) scroll.canScrollForward else scroll.canScrollBackward
            IconButton(onClick = { scope.launch { scroll.animateScrollBy(if (forward) step else -step) } }, enabled = enabled) {
                Icon(
                    if (forward) SimpIcons.KeyboardArrowRight else SimpIcons.KeyboardArrowLeft,
                    contentDescription = stringResource(if (forward) Res.string.home_scroll_more else Res.string.home_scroll_back),
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = if (enabled) 1f else 0.3f),
                )
            }
        }
    }
}

/** Over a cover the mouse is on: what a click does, and the button that plays without opening the page. */
@Composable
internal fun BoxScope.CoverActions(
    playing: Boolean = false,
    onPlay: (() -> Unit)? = null,
    onMenu: (() -> Unit)? = null,
) {
    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.4f)))
    if (onPlay == null) {
        Icon(
            if (playing) SimpIcons.GraphicEq else SimpIcons.PlayArrow,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.align(Alignment.Center).fillMaxSize(0.42f),
        )
    } else {
        IconButton(onClick = onPlay, modifier = Modifier.align(Alignment.BottomEnd)) {
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    SimpIcons.PlayArrow,
                    contentDescription = stringResource(Res.string.list_play),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
    if (onMenu != null) {
        IconButton(onClick = onMenu, modifier = Modifier.align(Alignment.TopEnd)) {
            Icon(SimpIcons.MoreVert, contentDescription = stringResource(Res.string.home_song_options), tint = Color.White)
        }
    }
}

@Composable
internal fun playlistHolder(
    title: String,
    size: Dp,
): Painter = rememberCoverPainter(title, size)

@Composable
internal fun ShelfCard(
    width: Dp,
    title: String,
    subtitle: String?,
    cover: String?,
    holder: Painter = rememberHolderPainter(square = true),
    shape: Shape = RoundedCornerShape(12.dp),
    centered: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    /** Plays it without opening it, with the mouse over. Null when a click already plays. */
    onPlay: (() -> Unit)? = null,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Column(
        modifier =
            Modifier
                .width(width)
                .hoverable(source)
                .clip(RoundedCornerShape(12.dp))
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .onRightClick(onLongClick),
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Box(Modifier.size(width).clip(shape)) {
            ShelfCover(cover, holder, Modifier.fillMaxSize())
            // Only songs have a menu to open with a long press, and a click on them plays.
            if (hovered && (onPlay != null || onLongClick != null)) CoverActions(onPlay = onPlay, onMenu = onLongClick)
        }
        Spacer(Modifier.height(8.dp))
        TitleText(title)
        // Holds its line when empty, so the row keeps one height.
        if (subtitle != null) SubtitleText(subtitle)
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
internal fun ShelfCover(
    url: String?,
    holder: Painter,
    modifier: Modifier,
) {
    AsyncImage(
        model = url,
        placeholder = holder,
        error = holder,
        fallback = holder,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

@Composable
internal fun TitleText(text: String) =
    Text(
        text = text,
        style = typo().titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )

@Composable
internal fun SubtitleText(text: String) =
    Text(
        text = text,
        style = typo().bodySmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )

/** "1 canción", "20 canciones". */
@Composable
internal fun songCount(count: Int): String = pluralStringResource(Res.plurals.liked_songs_count, count, count)
