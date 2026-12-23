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

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.maxrave.domain.data.entities.SongEntity
import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.simpmusic.Platform
import com.maxrave.simpmusic.getPlatform
import com.maxrave.simpmusic.ui.icon.PlayArrow
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.theme.ArtworkShape
import com.maxrave.simpmusic.ui.theme.desktopPanelDark
import com.maxrave.simpmusic.ui.theme.scaledSp
import com.maxrave.simpmusic.ui.theme.typo

/** The computer's window has room for a song's album and length beside its name. */
val LocalSongColumns = staticCompositionLocalOf { false }

private val COLUMNS_FROM = 520.dp
private val LENGTH_WIDTH = 64.dp
private val TINT_HEIGHT = 460.dp

/**
 * The colour of a playlist's, album's or artist's page. On a phone it is the page; on a computer a
 * whole window of one colour is too much, so it is only the light at its top.
 */
@Composable
fun Modifier.pageTint(color: Color): Modifier {
    if (getPlatform() != Platform.Desktop) return background(color)
    val panel = desktopPanelDark
    return background(panel).drawBehind {
        val bottom = TINT_HEIGHT.toPx()
        drawRect(
            Brush.verticalGradient(
                0f to color.copy(alpha = 0.85f),
                0.45f to color.copy(alpha = 0.38f),
                1f to color.copy(alpha = 0f),
                startY = 0f,
                endY = bottom,
            ),
        )
    }
}

private val onDesktop = getPlatform() == Platform.Desktop

/** The header of a page laid out sideways: on the computer its name is what one reads first. */
val wideHeaderCover: Dp = if (onDesktop) 232.dp else 280.dp

@Composable
fun wideHeaderTitle(): TextStyle = if (onDesktop) typo().titleLarge.copy(fontSize = scaledSp(40), lineHeight = scaledSp(48)) else typo().headlineSmall

/** The song's name, and beside it its album and length where the row is wide enough. */
@Composable
fun SongColumns(
    track: Track?,
    song: SongEntity?,
    color: Color,
    enabled: Boolean,
    modifier: Modifier,
    name: @Composable ColumnScope.() -> Unit,
) {
    if (!enabled) {
        Column(modifier, verticalArrangement = Arrangement.SpaceEvenly, content = name)
        return
    }
    val album = track?.album?.name?.takeIf { it.isNotBlank() } ?: song?.albumName.orEmpty()
    val length = track?.durationSeconds?.takeIf { it > 0 } ?: song?.durationSeconds?.takeIf { it > 0 }
    Layout(
        modifier = modifier,
        content = {
            Column(content = name)
            Text(album, style = typo().bodySmall, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(length?.let(::songLength).orEmpty(), style = typo().bodySmall, color = color, maxLines = 1, textAlign = TextAlign.End)
        },
    ) { (nameBox, albumText, lengthText), constraints ->
        val width = constraints.maxWidth
        if (width < COLUMNS_FROM.roundToPx()) {
            val placed = nameBox.measure(constraints)
            layout(placed.width, placed.height) { placed.placeRelative(0, 0) }
        } else {
            val last = LENGTH_WIDTH.roundToPx()
            val nameWidth = ((width - last) * 0.56f).toInt()
            val gap = 24.dp.roundToPx()
            val placedName = nameBox.measure(Constraints.fixedWidth(nameWidth - gap))
            val placedAlbum = albumText.measure(Constraints.fixedWidth(width - last - nameWidth))
            val placedLength = lengthText.measure(Constraints.fixedWidth(last))
            val height = maxOf(placedName.height, placedAlbum.height, placedLength.height)
            layout(width, height) {
                placedName.placeRelative(0, (height - placedName.height) / 2)
                placedAlbum.placeRelative(nameWidth, (height - placedAlbum.height) / 2)
                placedLength.placeRelative(width - last, (height - placedLength.height) / 2)
            }
        }
    }
}

internal fun songLength(seconds: Int): String {
    val hours = seconds / 3600
    val minutes = seconds / 60 % 60
    val rest = (seconds % 60).toString().padStart(2, '0')
    return if (hours > 0) "$hours:${minutes.toString().padStart(2, '0')}:$rest" else "$minutes:$rest"
}

/** The play mark over a song's cover while the pointer is on its row. */
@Composable
fun HoverPlay(row: InteractionSource) {
    if (!LocalSongColumns.current) return
    val hovered by row.collectIsHoveredAsState()
    androidx.compose.animation.AnimatedVisibility(hovered, enter = fadeIn(tween(100)), exit = fadeOut(tween(100))) {
        Box(Modifier.fillMaxSize().clip(ArtworkShape).background(Color.Black.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) {
            Icon(SimpIcons.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
        }
    }
}
