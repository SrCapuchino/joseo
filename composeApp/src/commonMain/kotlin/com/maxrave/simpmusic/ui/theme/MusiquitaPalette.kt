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

package com.maxrave.simpmusic.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp

// Added for Musiquita: its palettes and its aurora page background (docs/diseno.md).

const val MUSIQUITA_PALETTE_KEY = "musiquita_palette"
const val MUSIQUITA_AURORA_KEY = "musiquita_aurora"

/** [id] is what settings store, so it never changes; [accent] seeds the colour scheme. */
enum class MusiquitaPalette(
    val id: String,
    val label: String,
    val accent: Color,
    val aurora: List<Color>,
) {
    AURORA("aurora", "Aurora", Color(0xFF8B5CF6), listOf(Color(0xFF7C3AED), Color(0xFF06B6D4), Color(0xFFEC4899))),
    SUNSET("sunset", "Atardecer", Color(0xFFFB7185), listOf(Color(0xFFF43F5E), Color(0xFFF59E0B), Color(0xFF8B5CF6))),
    OCEAN("ocean", "Océano", Color(0xFF38BDF8), listOf(Color(0xFF0EA5E9), Color(0xFF22D3EE), Color(0xFF6366F1))),
    NEON("neon", "Neón", Color(0xFFA3E635), listOf(Color(0xFF84CC16), Color(0xFF22D3EE), Color(0xFFE879F9))),
    SAKURA("sakura", "Sakura", Color(0xFFF472B6), listOf(Color(0xFFF9A8D4), Color(0xFFC084FC), Color(0xFFFDA4AF))),
    FOREST("forest", "Bosque", Color(0xFF34D399), listOf(Color(0xFF059669), Color(0xFF84CC16), Color(0xFF0EA5E9))),
    LAVA("lava", "Lava", Color(0xFFF97316), listOf(Color(0xFFDC2626), Color(0xFFF97316), Color(0xFF7C2D12))),
    MONO("mono", "Mono", Color(0xFFE5E5E5), listOf(Color(0xFF404040), Color(0xFF737373), Color(0xFFA3A3A3))),
    GALAXY("galaxy", "Galaxia", Color(0xFF818CF8), listOf(Color(0xFF312E81), Color(0xFF7C3AED), Color(0xFF0EA5E9))),
    CANDY("candy", "Caramelo", Color(0xFFFF6AD5), listOf(Color(0xFFFF6AD5), Color(0xFF94D0FF), Color(0xFFC774E8))),
    VAPOR("vapor", "Vaporwave", Color(0xFF22D3EE), listOf(Color(0xFFFF71CE), Color(0xFF01CDFE), Color(0xFFB967FF))),
    GOLD("gold", "Oro", Color(0xFFFBBF24), listOf(Color(0xFFB45309), Color(0xFFFBBF24), Color(0xFF78350F))),
    CHERRY("cherry", "Cereza", Color(0xFFF43F5E), listOf(Color(0xFF881337), Color(0xFFF43F5E), Color(0xFF4C0519))),
    MINT("mint", "Menta", Color(0xFF5EEAD4), listOf(Color(0xFF2DD4BF), Color(0xFFA7F3D0), Color(0xFF38BDF8))),
    COFFEE("coffee", "Café", Color(0xFFD6A676), listOf(Color(0xFF78350F), Color(0xFFA16207), Color(0xFF44403C))),
    ARCTIC("arctic", "Ártico", Color(0xFFBAE6FD), listOf(Color(0xFFE0F2FE), Color(0xFF7DD3FC), Color(0xFF64748B))),
    MATRIX("matrix", "Matrix", Color(0xFF22C55E), listOf(Color(0xFF14532D), Color(0xFF22C55E), Color(0xFF052E16))),
    PEACH("peach", "Melocotón", Color(0xFFFDBA74), listOf(Color(0xFFFDBA74), Color(0xFFFDA4AF), Color(0xFFFDE68A))),
    ;

    companion object {
        fun fromId(id: String?): MusiquitaPalette = entries.firstOrNull { it.id == id } ?: AURORA
    }
}

/** The three aurora colours of the current theme, or null when pages draw a flat background. */
val LocalAurora = staticCompositionLocalOf<List<Color>?> { null }

/** Aurora colours for a free accent: the accent itself, pulled halfway to cyan and to pink. */
fun auroraFrom(accent: Color): List<Color> = listOf(accent, lerp(accent, Color(0xFF06B6D4), 0.5f), lerp(accent, Color(0xFFEC4899), 0.5f))

/** Centre of each blob as a share of the page, and its strength next to the first one. */
private val AuroraBlobs = listOf(Offset(0.10f, 0.08f) to 1f, Offset(0.95f, 0.35f) to 0.9f, Offset(0.25f, 0.85f) to 0.8f)

/**
 * Three soft blobs over [base] and a vignette that darkens towards the bottom, where the text ends. It
 * stays light enough for the bar and the mini player to have colour to refract. Deliberately still: the
 * glass surfaces refract this page, so moving it would make every one of them redraw on every frame.
 *
 * Keeps its brushes while the size stays the same, so a page and its glass can both draw it cheaply.
 */
class AuroraPainter(
    private val colors: List<Color>,
    private val base: Color,
    private val isDark: Boolean,
) {
    private var paintedFor = Size.Unspecified
    private var layers: List<Brush> = emptyList()

    fun draw(scope: DrawScope) =
        with(scope) {
            if (size != paintedFor) {
                paintedFor = size
                layers = brushes(size)
            }
            drawRect(base)
            layers.forEach { drawRect(it) }
        }

    private fun brushes(size: Size): List<Brush> {
        val strength = if (isDark) 0.56f else 0.42f
        val radius = size.maxDimension * 0.95f * 0.7071f
        val blobs =
            AuroraBlobs.zip(colors).map { (blob, color) ->
                val (center, share) = blob
                Brush.radialGradient(
                    0f to color.copy(alpha = strength * share),
                    0.35f to color.copy(alpha = strength * share * 0.5f),
                    0.8f to color.copy(alpha = 0f),
                    center = Offset(size.width * center.x, size.height * center.y),
                    radius = radius,
                )
            }
        val vignette =
            if (isDark) {
                Brush.verticalGradient(0f to Color.Transparent, 0.4f to base.copy(alpha = 0.28f), 1f to base.copy(alpha = 0.34f))
            } else {
                Brush.verticalGradient(0f to base.copy(alpha = 0f), 1f to base.copy(alpha = 0.35f))
            }
        return blobs + vignette
    }
}

fun Modifier.auroraBackground(
    colors: List<Color>,
    base: Color,
    isDark: Boolean,
): Modifier =
    drawWithCache {
        val painter = AuroraPainter(colors, base, isDark)
        onDrawBehind { painter.draw(this) }
    }
