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

package com.maxrave.simpmusic.playlistimport

/** More lines than this is not a playlist somebody pasted. */
private const val MAX_SONGS = 10_000

/**
 * Songs out of a file or of pasted text: a CSV with a header row (Exportify, TuneMyMusic, Soundiiz) or
 * one song per line ("Artist - Title", "Title by Artist", "Artist⇥Title"). A CSV may hold several
 * playlists. Empty when nothing in it names both a song and who sings it: a title alone would bring
 * whatever song happens to share it.
 */
internal fun parsePlaylistText(
    text: String,
    fallbackName: String,
): List<SourcePlaylist> {
    val clean = text.removePrefix("\uFEFF").trim()
    if (clean.isEmpty()) return emptyList()
    return parseCsv(clean, fallbackName) ?: parseLines(clean, fallbackName)
}

private fun parseLines(
    text: String,
    name: String,
): List<SourcePlaylist> {
    val songs = text.lineSequence().mapNotNull(::songFromLine).take(MAX_SONGS).toList()
    return if (songs.isEmpty()) emptyList() else listOf(SourcePlaylist(name, songs))
}

private val LINE_NUMBER = Regex("""^\s*\d{1,4}\s*[.)]\s+""")
private val DASH = Regex("""\s+[-–—]\s+""")
private val BY = Regex("""\s+by\s+""", RegexOption.IGNORE_CASE)

private fun songFromLine(raw: String): SourceSong? {
    val line = raw.replace(LINE_NUMBER, "").trim().trim('"')
    if ('\t' in line) {
        val cells = line.split('\t').map { it.trim() }.filter { it.isNotEmpty() }
        return if (cells.size >= 2) song(artist = cells[0], title = cells[1]) else null
    }
    // Only the first dash parts them: "Queen - Bohemian Rhapsody - Remastered 2011".
    DASH.find(line)?.let { return song(artist = line.substring(0, it.range.first), title = line.substring(it.range.last + 1)) }
    // And the last "by", which a title may well contain.
    BY.findAll(line).lastOrNull()?.let { return song(artist = line.substring(it.range.last + 1), title = line.substring(0, it.range.first)) }
    return null
}

private fun song(
    artist: String,
    title: String,
): SourceSong? = SourceSong(title.trim(), splitArtists(artist)).takeIf { it.title.isNotEmpty() && it.artists.isNotEmpty() }

private val TITLE_COLUMNS = setOf("trackname", "title", "track", "song", "songname", "name", "titulo", "cancion", "nombre")
private val ARTIST_COLUMNS = setOf("artistnames", "artistname", "artist", "artists", "artista", "artistas")
private val ALBUM_COLUMNS = setOf("albumname", "album")
private val MILLIS_COLUMNS = setOf("durationms", "trackdurationms")
private val LENGTH_COLUMNS = setOf("duration", "length", "duracion")
private val PLAYLIST_COLUMNS = setOf("playlistname", "playlist")

/** Null when [text] has no header naming a song column and an artist column. */
private fun parseCsv(
    text: String,
    fallbackName: String,
): List<SourcePlaylist>? {
    val firstLine = text.lineSequence().first()
    val delimiter = listOf(',', ';', '\t').maxBy { candidate -> firstLine.count { it == candidate } }
    if (delimiter !in firstLine) return null
    val header = csvRows(firstLine, delimiter).first().map(::columnName)

    fun column(names: Set<String>) = header.indexOfFirst { it in names }
    val title = column(TITLE_COLUMNS)
    val artist = column(ARTIST_COLUMNS)
    if (title < 0 || artist < 0) return null
    val album = column(ALBUM_COLUMNS)
    val millis = column(MILLIS_COLUMNS)
    val length = column(LENGTH_COLUMNS)
    val playlist = column(PLAYLIST_COLUMNS)

    val lists = LinkedHashMap<String, MutableList<SourceSong>>()
    csvRows(text, delimiter).drop(1).take(MAX_SONGS).forEach { row ->
        fun cell(index: Int) = row.getOrNull(index)?.trim().orEmpty()
        val found =
            SourceSong(
                title = cell(title),
                artists = splitArtists(cell(artist)),
                album = cell(album).ifEmpty { null },
                seconds = cell(millis).toLongOrNull()?.let { (it / 1000).toInt() } ?: lengthInSeconds(cell(length)),
            )
        if (found.title.isEmpty() || found.artists.isEmpty()) return@forEach
        lists.getOrPut(cell(playlist).ifEmpty { fallbackName }) { mutableListOf() }.add(found)
    }
    return lists.map { (name, songs) -> SourcePlaylist(name, songs) }
}

/** "Artist Name(s)" → "artistnames", "Título" → "titulo". */
private fun columnName(raw: String): String =
    raw
        .lowercase()
        .map { ACCENTS[it] ?: it }
        .filter { it in 'a'..'z' }
        .joinToString("")

private val ACCENTS = mapOf('á' to 'a', 'é' to 'e', 'í' to 'i', 'ó' to 'o', 'ú' to 'u', 'ñ' to 'n')

/** "3:28" or "1:02:03" or a plain number of seconds; 0 when it is neither. */
private fun lengthInSeconds(text: String): Int {
    val parts = text.split(':').map { it.trim().toIntOrNull() ?: return 0 }
    return if (parts.size > 3) 0 else parts.fold(0) { total, part -> total * 60 + part }
}

/** RFC 4180 rows: a quoted cell may hold the delimiter, a line break, and "" for a quote. */
private fun csvRows(
    text: String,
    delimiter: Char,
): Sequence<List<String>> =
    sequence {
        val row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && text.getOrNull(i + 1) == '"' -> {
                    cell.append('"')
                    i++
                }
                quoted && c == '"' -> quoted = false
                quoted -> cell.append(c)
                c == '"' && cell.isBlank() -> {
                    cell.clear()
                    quoted = true
                }
                c == delimiter -> {
                    row.add(cell.toString())
                    cell.clear()
                }
                c == '\n' -> {
                    row.add(cell.toString().trimEnd('\r'))
                    cell.clear()
                    if (row.any { it.isNotBlank() }) yield(row.toList())
                    row.clear()
                }
                else -> cell.append(c)
            }
            i++
        }
        row.add(cell.toString())
        if (row.any { it.isNotBlank() }) yield(row.toList())
    }
