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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.maxrave.simpmusic.ui.theme.fontFamily

// Added for Joseo: the covers the app makes itself. One bright colour and the name in black, the same
// for a mix, a playlist without a picture and a genre, so they are told from a record at a glance.

internal val COVER_COLOURS =
    listOf(
        Color(0xFFB8F34A),
        Color(0xFFFFB3D9),
        Color(0xFF6FE7F2),
        Color(0xFFFFC44D),
        Color(0xFFC9A7FF),
        Color(0xFFFF8F70),
        Color(0xFF7CF0B4),
        Color(0xFF9EC5FF),
    )

/** Always the same one for the same name. */
internal fun coverColour(title: String): Color = COVER_COLOURS[title.hashCode().mod(COVER_COLOURS.size)]

/** Under this the name cannot be read, and its first letter stands for it. */
private val NAME_FROM = 96.dp

/** What a cover of this size says: the whole name, or its first letter or digit in capitals. */
internal fun coverText(
    title: String,
    whole: Boolean,
): String {
    val name = title.trim()
    if (whole) return name
    val at = name.indexOfFirst { it.isLetterOrDigit() }
    return if (at < 0) name.take(1) else name.substring(at, at + 1).uppercase()
}

@Composable
internal fun rememberCoverPainter(
    title: String,
    size: Dp,
    /** False where the name is already on the picture: only a large, faint initial. */
    named: Boolean = true,
): Painter {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val family: FontFamily = fontFamily()
    return remember(title, size, named, density, family) {
        with(density) {
            val side = size.toPx()
            val whole = named && size >= NAME_FROM
            // By the cover's size and not in sp: it is a drawing, and must not outgrow its frame.
            val letters = if (!named) side * 0.8f else if (whole) side * (if (title.length > 14) 0.115f else 0.145f) else side * 0.46f
            val text =
                measurer.measure(
                    text = coverText(title, whole),
                    style =
                        TextStyle(
                            color = Color.Black.copy(alpha = if (named) 1f else 0.1f),
                            fontFamily = family,
                            fontWeight = FontWeight.Bold,
                            fontSize = letters.toSp(),
                            lineHeight = 1.1.em,
                        ),
                    overflow = TextOverflow.Ellipsis,
                    maxLines = if (whole) 3 else 1,
                    constraints = Constraints(maxWidth = (side * 0.84f).toInt().coerceAtLeast(1)),
                )
            CoverPainter(Size(side, side), coverColour(title), text, whole)
        }
    }
}

private class CoverPainter(
    override val intrinsicSize: Size,
    private val colour: Color,
    private val text: TextLayoutResult,
    private val whole: Boolean,
) : Painter() {
    override fun DrawScope.onDraw() {
        drawRect(colour)
        val at =
            if (whole) {
                Offset(size.width * 0.08f, size.height * 0.07f)
            } else {
                Offset((size.width - text.size.width) / 2f, (size.height - text.size.height) / 2f)
            }
        drawText(text, topLeft = at)
    }
}
