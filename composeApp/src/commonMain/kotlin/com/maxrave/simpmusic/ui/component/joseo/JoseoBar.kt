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

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.maxrave.simpmusic.Platform
import com.maxrave.simpmusic.expect.ui.PlatformBackdrop
import com.maxrave.simpmusic.extension.barBlurStyle
import com.maxrave.simpmusic.extension.ultraThinBarStyle
import com.maxrave.simpmusic.getPlatform
import com.maxrave.simpmusic.ui.theme.LocalAurora
import com.maxrave.simpmusic.ui.theme.LocalIsDarkTheme
import com.maxrave.simpmusic.ui.theme.LocalLiquidGlassEnabled
import com.maxrave.simpmusic.ui.theme.desktopPanelDark
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur

// Added for Joseo: what is behind a page's own header once the page scrolls under it.

/** How far past the header the blur takes to go. */
private val FADE = 28.dp

/** The page blurred behind a header [height] tall, melting into it below instead of ending in a line. */
@Composable
internal fun BoxScope.HeaderBlur(
    visible: Boolean,
    height: Dp,
    hazeState: HazeState,
    /** What [rememberPageBackdrop] recorded: with it the header keeps the colours of the aurora. */
    backdrop: PlatformBackdrop,
) {
    val shown by animateFloatAsState(if (visible) 1f else 0f, label = "headerBlur")
    if (shown == 0f) return
    val page = MaterialTheme.colorScheme.background
    Box(
        Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(height + FADE)
            .graphicsLayer {
                alpha = shown
                compositingStrategy = CompositingStrategy.Offscreen
            }.drawWithContent {
                drawContent()
                val solid = (1f - (FADE * 1.5f).toPx() / size.height).coerceIn(0f, 1f)
                drawRect(
                    Brush.verticalGradient(
                        0f to Color.Black,
                        solid to Color.Black,
                        solid + (1f - solid) * 0.5f to Color.Black.copy(alpha = 0.5f),
                        1f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }.then(
                if (LocalLiquidGlassEnabled.current && LocalAurora.current != null && getPlatform() != Platform.Desktop) {
                    Modifier.drawBackdrop(
                        backdrop = backdrop,
                        shape = { RectangleShape },
                        effects = { blur(24.dp.toPx()) },
                        highlight = null,
                        shadow = null,
                        onDrawSurface = { drawRect(page.copy(alpha = 0.3f)) },
                    )
                } else {
                    // A computer's page is a panel of one colour, not the theme's background.
                    val panel = if (LocalIsDarkTheme.current) desktopPanelDark else MaterialTheme.colorScheme.surfaceContainer
                    Modifier.hazeBlur(HazeInput.Sources(hazeState), if (getPlatform() == Platform.Desktop) barBlurStyle(panel, 0.6f) else ultraThinBarStyle())
                },
            ),
    )
}
