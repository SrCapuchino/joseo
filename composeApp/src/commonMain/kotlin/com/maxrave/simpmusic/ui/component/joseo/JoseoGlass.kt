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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.maxrave.simpmusic.expect.ui.PlatformBackdrop
import com.maxrave.simpmusic.ui.component.taste.libraryCardColor
import com.maxrave.simpmusic.ui.theme.AuroraPainter
import com.maxrave.simpmusic.ui.theme.LocalAurora
import com.maxrave.simpmusic.ui.theme.LocalIsDarkTheme
import com.maxrave.simpmusic.ui.theme.LocalLiquidGlassEnabled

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

/** The light on a pane of glass of this [shape]: a reflection from above and a lit edge. */
internal fun DrawScope.drawGlassLight(
    shape: Shape,
    isDark: Boolean,
) {
    val outline = shape.createOutline(size, layoutDirection, this)
    val glow = if (isDark) 0.16f else 0.5f
    drawOutline(
        outline,
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = glow),
            0.45f to Color.White.copy(alpha = glow * 0.25f),
            0.75f to Color.White.copy(alpha = 0f),
            1f to Color.White.copy(alpha = glow * 0.3f),
        ),
    )
    // Half of the stroke falls outside the pane and is clipped away.
    drawOutline(
        outline,
        Brush.linearGradient(
            0f to Color.White.copy(alpha = if (isDark) 0.55f else 0.95f),
            0.5f to Color.White.copy(alpha = if (isDark) 0.14f else 0.5f),
            1f to Color.White.copy(alpha = if (isDark) 0.34f else 0.8f),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ),
        style = Stroke(width = 2.dp.toPx()),
    )
}

/**
 * A card made of the same glass, without its blur: cards scroll by the dozen, and blurring each one on
 * every frame would make the lists stutter. It lets the aurora through instead. With glass turned off
 * it is the plain card.
 */
@Composable
fun Modifier.glassCard(shape: Shape): Modifier {
    if (!LocalLiquidGlassEnabled.current) return clip(shape).background(libraryCardColor())
    val isDark = LocalIsDarkTheme.current
    val tint = if (isDark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.55f)
    return clip(shape).drawWithCache {
        onDrawBehind {
            drawRect(tint)
            drawGlassLight(shape, isDark)
        }
    }
}

/** The glass of the player's own controls, over the colours of the cover: dark in every theme. */
internal fun Modifier.playerGlass(shape: Shape): Modifier =
    clip(shape).drawWithCache {
        onDrawBehind {
            drawRect(Color.White.copy(alpha = 0.10f))
            drawGlassLight(shape, isDark = true)
        }
    }
