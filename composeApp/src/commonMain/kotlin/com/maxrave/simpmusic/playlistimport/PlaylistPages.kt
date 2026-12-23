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

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

private val json = Json { ignoreUnknownKeys = true }

/** Spotify's embedded player shows no more songs than this, however long the list is. */
internal const val SPOTIFY_LINK_LIMIT = 100

/** Reads the public page of Spotify's embedded player; null when it holds no list, as for a private one. */
internal fun parseSpotifyEmbed(html: String): SourcePlaylist? {
    val entity =
        scriptJson(html, "__NEXT_DATA__")
            .path("props", "pageProps", "state", "data", "entity") as? JsonObject ?: return null
    val songs =
        entity.list("trackList").mapNotNull { track ->
            SourceSong(
                title = track.text("title") ?: return@mapNotNull null,
                artists = splitArtists(track.text("subtitle")),
                seconds = ((track.number("duration") ?: 0L) / 1000).toInt(),
            )
        }
    val covers = (entity["coverArt"] as? JsonObject).list("sources")
    return SourcePlaylist(
        name = entity.text("name") ?: entity.text("title").orEmpty(),
        songs = songs,
        cover = covers.maxByOrNull { it.number("width") ?: 0L }?.text("url"),
        partial = songs.size >= SPOTIFY_LINK_LIMIT,
    )
}

/** Name, cover and length of a Deezer list, or null when Deezer answers with an error. */
internal fun parseDeezerHeader(body: String): DeezerHeader? {
    val root = parse(body) as? JsonObject ?: return null
    if (root["error"] != null) return null
    return DeezerHeader(
        name = root.text("title") ?: return null,
        cover = root.text("picture_xl") ?: root.text("cover_xl"),
        size = root.number("nb_tracks")?.toInt() ?: 0,
        // An album's songs do not repeat its cover artist when they have their own.
        artist = (root["artist"] as? JsonObject)?.text("name"),
        loved = root.flag("is_loved_track"),
    )
}

/** Among somebody's Deezer lists, the number of the one with their favourites. */
internal fun parseDeezerLoved(body: String): String? =
    (parse(body) as? JsonObject).list("data").firstOrNull { it.flag("is_loved_track") }?.number("id")?.toString()

internal data class DeezerHeader(
    val name: String,
    val cover: String?,
    val size: Int,
    val artist: String?,
    val loved: Boolean = false,
)

/** One page of a Deezer list's songs, or null when it is not one. */
internal fun parseDeezerSongs(body: String): List<SourceSong>? {
    val data = (parse(body) as? JsonObject)?.get("data") as? JsonArray ?: return null
    return data.filterIsInstance<JsonObject>().mapNotNull { track ->
        SourceSong(
            title = track.text("title") ?: return@mapNotNull null,
            artists = listOfNotNull((track["artist"] as? JsonObject)?.text("name")),
            album = (track["album"] as? JsonObject)?.text("title"),
            seconds = track.number("duration")?.toInt() ?: 0,
        )
    }
}

/** Reads Apple Music's public web page. Sections are told apart by the kind Apple gives them. */
internal fun parseApplePage(html: String): SourcePlaylist? {
    val sections = scriptJson(html, "serialized-server-data")?.sections() ?: return null
    val header = sections.firstOrNull { it.text("itemKind") == "containerDetailHeaderLockup" }.list("items").firstOrNull() ?: return null
    val songs =
        sections
            .filter { it.text("itemKind") == "trackLockup" }
            .flatMap { it.list("items") }
            .mapNotNull { track ->
                SourceSong(
                    title = track.text("title") ?: return@mapNotNull null,
                    // An album's songs name no artist when it is the album's own.
                    artists = splitArtists(track.text("artistName") ?: header.list("subtitleLinks").firstOrNull()?.text("title")),
                    seconds = ((track.number("duration") ?: 0L) / 1000).toInt(),
                )
            }
    val total = header.number("trackCount")?.toInt() ?: 0
    return SourcePlaylist(
        name = header.text("title").orEmpty(),
        songs = songs,
        cover =
            header
                .path("artwork", "dictionary", "url")
                ?.let { it as? JsonPrimitive }
                ?.contentOrNull
                ?.replace("{w}x{h}", "544x544")
                ?.replace("{c}", "bb")
                ?.replace("{f}", "jpg"),
        partial = total > songs.size,
    )
}

/** A credit written in one line, as the separate people it names. */
internal fun splitArtists(credit: String?): List<String> =
    credit
        .orEmpty()
        .replace('\u00A0', ' ')
        .split(',', '&', ';')
        .map { it.trim() }
        .filter { it.isNotEmpty() }

private fun parse(body: String): JsonElement? = runCatching { json.parseToJsonElement(body) }.getOrNull()

/** The JSON a page carries in its script tag of this [id]. */
private fun scriptJson(
    html: String,
    id: String,
): JsonElement? {
    val at = html.indexOf("id=\"$id\"").takeIf { it >= 0 } ?: return null
    val start = html.indexOf('>', at).takeIf { it >= 0 } ?: return null
    val end = html.indexOf("</script>", start).takeIf { it >= 0 } ?: return null
    return parse(html.substring(start + 1, end))
}

/** The first "sections" list anywhere under here: Apple has already moved it once. */
private fun JsonElement.sections(depth: Int = 0): List<JsonObject>? {
    if (depth > 6) return null
    return when (this) {
        is JsonObject ->
            (this["sections"] as? JsonArray)?.filterIsInstance<JsonObject>()
                ?: values.firstNotNullOfOrNull { it.sections(depth + 1) }
        is JsonArray -> firstNotNullOfOrNull { it.sections(depth + 1) }
        else -> null
    }
}

private fun JsonElement?.path(vararg keys: String): JsonElement? = keys.fold(this) { at, key -> (at as? JsonObject)?.get(key) }

private fun JsonObject?.list(key: String): List<JsonObject> = (this?.get(key) as? JsonArray).orEmpty().filterIsInstance<JsonObject>()

private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

private fun JsonObject.flag(key: String): Boolean = (this[key] as? JsonPrimitive)?.booleanOrNull == true

private fun JsonObject.number(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull
