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
package com.maxrave.simpmusic.sala

import org.jetbrains.compose.resources.StringResource
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.room_mood_blue
import simpmusic.composeapp.generated.resources.room_mood_focus
import simpmusic.composeapp.generated.resources.room_mood_happy
import simpmusic.composeapp.generated.resources.room_mood_party
import simpmusic.composeapp.generated.resources.room_mood_relax
import simpmusic.composeapp.generated.resources.room_style_bachata
import simpmusic.composeapp.generated.resources.room_style_electronic
import simpmusic.composeapp.generated.resources.room_style_flamenco
import simpmusic.composeapp.generated.resources.room_style_house
import simpmusic.composeapp.generated.resources.room_style_indie
import simpmusic.composeapp.generated.resources.room_style_jazz
import simpmusic.composeapp.generated.resources.room_style_metal
import simpmusic.composeapp.generated.resources.room_style_pop
import simpmusic.composeapp.generated.resources.room_style_rap
import simpmusic.composeapp.generated.resources.room_style_reggae
import simpmusic.composeapp.generated.resources.room_style_reggaeton
import simpmusic.composeapp.generated.resources.room_style_rnb
import simpmusic.composeapp.generated.resources.room_style_rock
import simpmusic.composeapp.generated.resources.room_style_salsa
import simpmusic.composeapp.generated.resources.room_style_techno
import simpmusic.composeapp.generated.resources.room_style_trap

// Added for Joseo. The ids travel to the other phones: never rename one.

/** A mood of YouTube's own radio builder; [chip] is its code there and [words] what a playlist like it is called. */
enum class SalaMood(
    val id: String,
    val chip: String,
    val words: String,
    val label: StringResource,
) {
    HAPPY("alegre", "RDATmb", "alegr|feliz|happy|sentirse bien|feel good|verano|summer", Res.string.room_mood_happy),
    PARTY("fiesta", "RDATmY", "fiesta|party|dance|club|perre|hits|exitos|himnos", Res.string.room_mood_party),
    RELAX("relax", "RDATmX", "relax|chill|tranquil|suave|romantic|acustic|acoustic", Res.string.room_mood_relax),
    BLUE("melancolia", "RDATmc", "trist|sad|balad|romantic|desamor|love|corazon", Res.string.room_mood_blue),
    FOCUS("concentracion", "RDATma", "concentr|enfoque|focus|estudi|study|minimal|ambient|deep|instrumental", Res.string.room_mood_focus),
}

/**
 * A style: what to search for among YouTube Music's own playlists, the [words] one of them has to be
 * called by, and a [song] whose radio stands in when none is. YouTube has codes for genres too, but most
 * of them answer with nothing.
 */
enum class SalaStyle(
    val id: String,
    val song: String,
    val query: String,
    val words: String,
    val label: StringResource,
) {
    REGGAETON("regueton", "juRFjpB5Ppg", "reguetón", "regg?ae?ton|regueton|perre|urbano|flow", Res.string.room_style_reggaeton),
    HOUSE("house", "wU26xVT_vBU", "house", "house", Res.string.room_style_house),
    TECHNO("techno", "HTixB3-OXzM", "techno", "techno", Res.string.room_style_techno),
    ELECTRONIC("electronica", "LyHn4Gyl9pQ", "electrónica", "electr|dance|edm|tomorrowland|house|techno|guaracha", Res.string.room_style_electronic),
    POP("pop", "OsfAnsMY21M", "éxitos pop", "pop", Res.string.room_style_pop),
    RAP("rap", "H4RELGc9su8", "hip hop rap", "rap|hip", Res.string.room_style_rap),
    TRAP("trap", "2xlxX3KNLe0", "trap latino", "trap", Res.string.room_style_trap),
    ROCK("rock", "BSTsnWoslP4", "rock", "rock", Res.string.room_style_rock),
    INDIE("indie", "pqrUQrAcfo4", "indie", "indie|alternativ", Res.string.room_style_indie),
    RNB("rnb", "AdEKgwUqPKI", "r&b", "r&b|soul|rnb", Res.string.room_style_rnb),
    SALSA("salsa", "79OxD7KNlYw", "salsa", "salsa|niche|son cubano", Res.string.room_style_salsa),
    BACHATA("bachata", "BSkdG35ZuPU", "bachata", "bachata|romeo|royce", Res.string.room_style_bachata),
    FLAMENCO("flamenco", "0vq3qZwaXrw", "flamenco rumba", "flamenc|flamenq|rumba", Res.string.room_style_flamenco),
    REGGAE("reggae", "MUNNRAdizz0", "reggae", "reggae(?!ton)", Res.string.room_style_reggae),
    JAZZ("jazz", "ryA6eHZNnXY", "jazz", "jazz", Res.string.room_style_jazz),
    METAL("metal", "CHIWNDAwTqQ", "metal", "metal|thrash", Res.string.room_style_metal),
}

/** What the room wants to hear when nobody asks for a song. Nothing picked: a bit of everyone's taste. */
data class SalaAjustes(
    val mood: SalaMood? = null,
    val styles: Set<SalaStyle> = emptySet(),
) {
    val isEmpty get() = mood == null && styles.isEmpty()

    /** How it travels, as the title of the room's queue. It also tells a guest that the host is a Joseo. */
    fun encode(): String = listOf(MARK, mood?.id.orEmpty(), styles.joinToString(",") { it.id }).joinToString("|")

    companion object {
        private const val MARK = "joseo"

        /** Null when [text] is not one of ours. What another version knows and this one does not is left out. */
        fun decode(text: String): SalaAjustes? {
            val parts = text.split("|")
            if (parts.firstOrNull() != MARK) return null
            val styles = parts.getOrNull(2).orEmpty().split(",")
            return SalaAjustes(
                mood = SalaMood.entries.firstOrNull { it.id == parts.getOrNull(1) },
                styles = SalaStyle.entries.filterTo(LinkedHashSet()) { it.id in styles },
            )
        }
    }
}

/**
 * The playlists of [style] among [titles], as positions, the ones that suit [mood] first. The search
 * also brings what only shares a word with it, and the style in countries nobody in the room listens to.
 */
internal fun playlistsFor(
    style: SalaStyle,
    mood: SalaMood?,
    titles: List<String>,
): List<Int> {
    val wanted = Regex(style.words)
    val folded = titles.map { it.foldedTitle() }
    val fitting = folded.indices.filter { wanted.containsMatchIn(folded[it]) && !ELSEWHERE.containsMatchIn(folded[it]) }.take(MAX_LISTS)
    if (mood == null) return fitting
    val suits = Regex(mood.words)
    val (first, rest) = fitting.partition { suits.containsMatchIn(folded[it]) }
    return first.ifEmpty { rest }
}

private const val MAX_LISTS = 8

private val ELSEWHERE =
    Regex("turk|turco|indonesi|\\bj-|\\bk-|japan|japones|korea|corean|hindi|arab|frances|kollywood|mollywood|bollywood|jiwang|punjabi|tamil|navid|christmas|nino|kids|nz ")

private fun String.foldedTitle(): String =
    lowercase().map { ACCENTS[it] ?: it }.joinToString("")

private val ACCENTS = "áàäâéèëêíìïîóòöôúùüûñ".zip("aaaaeeeeiiiioooouuuun").toMap()
