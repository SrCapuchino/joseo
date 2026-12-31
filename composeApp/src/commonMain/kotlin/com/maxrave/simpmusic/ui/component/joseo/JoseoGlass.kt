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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.maxrave.simpmusic.Platform
import com.maxrave.simpmusic.expect.ui.PlatformBackdrop
import com.maxrave.simpmusic.getPlatform
import com.maxrave.simpmusic.ui.component.taste.libraryCardColor
import com.maxrave.simpmusic.ui.theme.AuroraPainter
import com.maxrave.simpmusic.ui.theme.LocalAurora
import com.maxrave.simpmusic.ui.theme.LocalIsDarkTheme

// Added for Joseo: what makes its glass read as glass (docs/diseno.md, "Cristal"): light on the top
// half, a lit edge all the way round, and something with colour behind to refract.

/**
 * What the glass of a page with the aurora refracts: the aurora itself, then the page's content. The
 * aurora is drawn by the navigation graph, outside the page, so recording the content alone left the
 * glass over a flat colour.
 */
@Composable
fun rememberPageBackdrop(): PlatformBackdrop {
    val page = MaterialTheme.colorScheme.background
    val aurora = LocalAurora.current
    val isDark = LocalIsDarkTheme.current
    val painter = remember(aurora, page, isDark) { aurora?.let { AuroraPainter(it, page, isDark) } }
    return rememberLayerBackdrop {
        if (painter == null) drawRect(page) else painter.draw(this)
        drawContent()
    }
}

/**
 * The light on a pane of glass of this [shape]: a faint sheen and a hairline that catches it on one
 * corner and gives a little back on the opposite one. Only for what floats over the page; drawn on
 * every card it turned the whole app into grey plates with an outline.
 */
internal fun DrawScope.drawGlassLight(
    shape: Shape,
    isDark: Boolean,
) {
    val outline = shape.createOutline(size, layoutDirection, this)
    val glow = if (isDark) 0.08f else 0.4f
    drawOutline(
        outline,
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = glow),
            0.5f to Color.White.copy(alpha = 0f),
        ),
    )
    drawGlassEdge(outline, isDark)
}

private fun DrawScope.drawGlassEdge(
    outline: Outline,
    isDark: Boolean,
) {
    // Half of the stroke falls outside the pane and is clipped away.
    drawOutline(
        outline,
        Brush.linearGradient(
            0f to Color.White.copy(alpha = if (isDark) 0.42f else 0.95f),
            0.5f to Color.White.copy(alpha = if (isDark) 0.05f else 0.35f),
            1f to Color.White.copy(alpha = if (isDark) 0.18f else 0.7f),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ),
        style = Stroke(width = 1.5.dp.toPx()),
    )
}

/**
 * The surface of what scrolls with the page: a tile, a card, a field. One calm tone and no edge, so the
 * covers carry the colour and the glass is kept for what floats. See-through over the aurora.
 */
@Composable
fun Modifier.flatCard(shape: Shape): Modifier = clip(shape).background(flatCardColour())

/** The tone of a [flatCard], for what draws its own shape. */
@Composable
fun flatCardColour(): Color =
    when {
        LocalIsDarkTheme.current -> Color.White.copy(alpha = 0.08f)
        LocalAurora.current != null && getPlatform() != Platform.Desktop -> Color.White.copy(alpha = 0.6f)
        else -> libraryCardColor()
    }

/** The player's own controls, over the colours of the cover: dark in every theme. */
internal fun Modifier.playerGlass(shape: Shape): Modifier =
    clip(shape).drawWithCache {
        onDrawBehind {
            drawRect(Color.White.copy(alpha = 0.13f))
            drawGlassEdge(shape.createOutline(size, layoutDirection, this), isDark = true)
        }
    }
