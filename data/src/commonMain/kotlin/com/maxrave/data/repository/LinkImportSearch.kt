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

package com.maxrave.data.repository

import com.maxrave.domain.data.model.browse.album.Track
import kotlin.math.abs

/** A song found for an import. When not [sure], it is the right song but perhaps another recording. */
internal class ImportMatch(
    val track: Track,
    val sure: Boolean,
)

/**
 * The strict rule ([pickLinkImportMatch]) first; then what it turns away for the way a title is written.
 * Services disagree on accents, on "- Remastered 2011" and "(From the film…)", on artist names and by
 * some seconds on the length, and none of that makes it another song.
 */
internal fun findImportMatch(
    title: String,
    artists: List<String>,
    durationSeconds: Int,
    candidates: List<Track>,
): ImportMatch? {
    pickLinkImportMatch(title, artists, durationSeconds, candidates)?.let { return ImportMatch(it, true) }
    val wanted = SongName.of(title, artists)
    val compared =
        candidates.mapIndexed { index, track ->
            val names = track.artists.orEmpty().map { it.name }
            val name = SongName.of(track.title, artists)
            val seconds = track.durationSeconds ?: 0
            Compared(
                track = track,
                index = index,
                title = wanted.titleShare(name),
                version = wanted.versionWith(name) == name.versionWith(wanted),
                artist = artists.isEmpty() || sharesArtist(artists, names, track.title),
                off = if (durationSeconds <= 0 || seconds <= 0) null else abs(seconds - durationSeconds),
            )
        }

    fun best(accept: (Compared) -> Boolean) = compared.filter(accept).maxWithOrNull(compareBy({ it.title }, { -(it.off ?: 0) }, { -it.index }))?.track
    best { it.version && it.artist && it.title >= CLOSE_TITLE && (it.off ?: 0) <= SAME_LENGTH }?.let { return ImportMatch(it, true) }
    // The same words to the second, near the top: the artist is written in another alphabet or by another name.
    best { it.version && it.title >= EQUAL_TITLE && it.off != null && it.off <= 2 && it.index < 3 }?.let { return ImportMatch(it, true) }
    return best { it.version && it.artist && it.title >= CLOSE_TITLE && (it.off ?: 0) <= OTHER_LENGTH }?.let { ImportMatch(it, false) }
}

/**
 * Only when no search found better: the same title by the same artist whatever the recording (live, a
 * remix…). Karaoke, covers and altered speeds are never taken.
 */
internal fun findOtherVersion(
    title: String,
    artists: List<String>,
    candidates: List<Track>,
): ImportMatch? {
    val wanted = SongName.of(title, artists)
    return candidates
        .firstOrNull { track ->
            val name = SongName.of(track.title, artists)
            artists.isNotEmpty() &&
                wanted.titleShare(name) >= EQUAL_TITLE &&
                sharesArtist(artists, track.artists.orEmpty().map { it.name }, track.title) &&
                (name.versionWith(wanted) - wanted.versionWith(name)).none { it in NEVER }
        }?.let { ImportMatch(it, false) }
}

/** The title without what services add to it, to search with when the full one finds nothing. */
internal fun plainTitle(title: String): String {
    val bare = title.replace(BRACKETS, " ").substringBefore(" - ").replace(UNBRACKETED_CREDIT, "").replace(Regex("\\s+"), " ").trim()
    return bare.ifEmpty { title }
}

/** What two copies of a playlist are compared by: its songs' bare titles. */
internal fun songKeys(titles: List<String>): Set<String> = titles.mapTo(HashSet()) { foldedWords(plainTitle(it)).joinToString("") }

/**
 * Whether [existing] (the songs of a playlist of the user's) is an earlier import of [source]. With the
 * same name a third of the smaller one is enough, since the earlier import may have missed many. Under
 * another name (renamed since) most of both has to be there, or a short list made by hand would be
 * filled with a chart that happens to contain it.
 */
internal fun isEarlierImport(
    source: Set<String>,
    existing: Set<String>,
    sameName: Boolean,
): Boolean {
    if (existing.isEmpty()) return sameName
    val shared = source.count { it in existing }
    return if (sameName) shared * 3 >= minOf(source.size, existing.size) else existing.size >= 5 && shared * 5 >= existing.size * 4 && shared * 2 >= source.size
}

private class Compared(
    val track: Track,
    val index: Int,
    val title: Float,
    val version: Boolean,
    val artist: Boolean,
    val off: Int?,
)

/** A title split into the song's own words and the ones around them, which may name a recording. */
private class SongName(
    val core: List<String>,
    val extra: List<String>,
) {
    fun titleShare(other: SongName): Float {
        val mine = core.filterNot { it in VERSIONS && it !in other.core }
        val theirs = other.core.filterNot { it in VERSIONS && it !in core }
        if (mine.isEmpty() || theirs.isEmpty()) return 0f
        if (mine.joinToString("") == theirs.joinToString("")) return 1f
        val a = mine.toSet()
        val b = theirs.toSet()
        return 2f * a.intersect(b).size / (a.size + b.size)
    }

    /** The recordings named beside the title, or in it by one side only ("Live Forever" is a title). */
    fun versionWith(other: SongName): Set<String> = (extra + core.filter { it !in other.core }).mapNotNull { VERSIONS[it] }.toSet()

    companion object {
        fun of(
            title: String,
            artists: List<String>,
        ): SongName {
            val brackets = BRACKETS.findAll(title).joinToString(" ") { it.value }
            val parts = title.replace(BRACKETS, " ").split(" - ", " – ", " | ").filter { it.isNotBlank() }
            // An upload is often called "Artist - Title".
            val named = parts.size > 1 && artists.any { sameArtist(foldedWords(it), foldedWords(parts.first())) }
            val own = if (named) parts.drop(1) else parts
            val core = own.firstOrNull().orEmpty().replace(UNBRACKETED_CREDIT, "")
            val extra = (own.drop(1).joinToString(" ") + " " + brackets).lowercase().replace(SAME_RECORDING, " ")
            return SongName(foldedWords(core).ifEmpty { foldedWords(title) }, foldedWords(extra))
        }
    }
}

internal fun sharesArtist(
    wanted: List<String>,
    credited: List<String>,
    title: String,
): Boolean {
    val inTitle = foldedWords(title)
    return wanted.map(::foldedWords).filter { it.isNotEmpty() }.any { name ->
        credited.any { sameArtist(name, foldedWords(it)) } || inTitle.windowed(name.size).any { it == name }
    }
}

private fun sameArtist(
    a: List<String>,
    b: List<String>,
): Boolean {
    if (a.isEmpty() || b.isEmpty()) return false
    if (a.joinToString("") == b.joinToString("")) return true
    val shared = a.toSet().intersect(b.toSet()).filter { it !in ARTICLES }
    return shared.isNotEmpty() && (shared.size * 2 >= minOf(a.size, b.size))
}

/** Lower case, without accents or punctuation. An apostrophe joins: "Don't" and "Dont" are one word. */
internal fun foldedWords(text: String): List<String> =
    buildString {
        for (char in text.lowercase()) {
            val at = ACCENTED.indexOf(char)
            when {
                at >= 0 -> append(PLAIN[at])
                char in "'’´`" || char in '\u0300'..'\u036f' -> Unit
                char.isLetterOrDigit() -> append(char)
                else -> append(' ')
            }
        }
    }.split(' ').filter { it.isNotEmpty() }

private const val ACCENTED = "áàäâãåāéèëêēěíìïîīóòöôõøōúùüûūñçčćšśžźżýÿłđğşț"
private const val PLAIN = "aaaaaaaeeeeeeiiiiiooooooouuuuuncccsszzzyyldgst"

private const val CLOSE_TITLE = 0.6f
private const val EQUAL_TITLE = 0.9f
private const val SAME_LENGTH = 12
private const val OTHER_LENGTH = 60

private val BRACKETS = Regex("""[(\[][^)\]]*[)\]]""")
private val UNBRACKETED_CREDIT = Regex("""\s(?:feat|ft|featuring)\b.*""", RegexOption.IGNORE_CASE)

/** Ways of naming the usual recording. */
private val SAME_RECORDING = Regex("""\b(?:original mix|radio mix|radio edit|radio version|single version|single edit|album version|original version|edit)\b""")

private val ARTICLES = setOf("the", "el", "la", "los", "las", "de", "del", "y", "and", "dj", "mc", "lil", "young")

internal val VERSIONS =
    mapOf(
        "live" to "live", "vivo" to "live", "directo" to "live", "concierto" to "live",
        "acoustic" to "acoustic", "acustico" to "acoustic", "acustica" to "acoustic", "unplugged" to "acoustic",
        "remix" to "remix", "remixed" to "remix", "rmx" to "remix", "mix" to "remix", "rework" to "remix", "bootleg" to "remix", "flip" to "remix", "vip" to "remix",
        "extended" to "extended", "demo" to "demo", "orchestral" to "orchestral",
        "instrumental" to "instrumental", "karaoke" to "karaoke", "tribute" to "cover", "cover" to "cover", "tributo" to "cover",
        "slowed" to "speed", "sped" to "speed", "nightcore" to "speed", "reverb" to "speed", "8d" to "speed",
    )
private val NEVER = setOf("instrumental", "karaoke", "cover", "speed")
