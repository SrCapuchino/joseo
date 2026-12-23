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

import com.maxrave.domain.data.entities.SongEntity
import com.maxrave.domain.data.model.importdata.ImportData
import com.maxrave.domain.data.model.importdata.ImportPlaylist
import com.maxrave.domain.data.model.importdata.ImportSong
import com.maxrave.domain.utils.MusicVideoType
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * A playlist sent from one Joseo to another: a file, through whatever app the two friends talk on. It
 * carries the songs themselves (their YouTube ids), so the other side has nothing to look up, and nothing
 * about who sends it: no account, no likes, no history.
 */
internal const val PLAYLIST_FILE_EXTENSION = "joseo"

/** Apps hand over a file of an extension they do not know under this type, so it is sent under it too. */
internal const val PLAYLIST_FILE_TYPE = "application/octet-stream"

/** The largest file worth reading: 10,000 songs take about 4 MB. */
const val MAX_PLAYLIST_FILE_BYTES = 8 * 1024 * 1024

private const val MAX_SHARED_SONGS = 10_000
private const val MAX_SHARED_PLAYLISTS = 50
private const val MAX_TEXT = 300
private val VIDEO_ID = Regex("^[A-Za-z0-9_-]{11}$")
private val CHANNEL_ID = Regex("^[A-Za-z0-9_-]{4,64}$")
private val NOT_IN_A_FILE_NAME = Regex("""[\\/:*?"<>|\p{Cntrl}]+""")

/** Where YouTube Music serves artwork from. */
private val COVER_HOSTS = listOf("googleusercontent.com", "ggpht.com", "ytimg.com")
private val COVER_URL = Regex("^https://([A-Za-z0-9.-]+)/\\S*$")

@Serializable
private data class SharedPlaylistFile(
    /** The version of the format, and what tells this file from any other JSON. */
    val joseo: Int,
    val songs: List<ImportSong> = emptyList(),
    val playlists: List<ImportPlaylist> = emptyList(),
)

private val sharedJson =
    Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

internal fun writeSharedPlaylist(
    title: String,
    cover: String?,
    songs: List<SongEntity>,
): String {
    val sent = songs.distinctBy { it.videoId }.map { it.toShared() }
    val file =
        SharedPlaylistFile(
            joseo = 1,
            songs = sent,
            playlists = listOf(ImportPlaylist(title, cover.safeCover(), sent.map { it.videoId })),
        )
    return sharedJson.encodeToString(SharedPlaylistFile.serializer(), file)
}

internal fun sharedPlaylistFileName(title: String): String =
    title.replace(NOT_IN_A_FILE_NAME, " ").replace(Regex("\\s+"), " ").trim().trim('.').take(60).trim().ifEmpty { "playlist" } + ".$PLAYLIST_FILE_EXTENSION"

/**
 * The playlists of a file made by [writeSharedPlaylist], or null when [text] is something else. The file
 * comes from outside, so only what looks like it should is kept: a cover from anywhere but YouTube would
 * tell a stranger's server who opened it.
 */
internal fun readSharedPlaylists(text: String): List<SourcePlaylist>? {
    val clean = text.removePrefix("\uFEFF").trimStart()
    if (!clean.startsWith('{') || clean.length > MAX_PLAYLIST_FILE_BYTES) return null
    val file =
        try {
            val root = sharedJson.parseToJsonElement(clean) as? JsonObject ?: return null
            if ("joseo" !in root) return null
            sharedJson.decodeFromJsonElement(SharedPlaylistFile.serializer(), root)
        } catch (e: SerializationException) {
            return null
        }
    val songs =
        file.songs
            .asSequence()
            .filter { VIDEO_ID.matches(it.videoId) && it.title.isNotBlank() }
            .distinctBy { it.videoId }
            .take(MAX_SHARED_SONGS)
            .map { it.checked() }
            .associateBy { it.videoId }
    return file.playlists.take(MAX_SHARED_PLAYLISTS).map { playlist ->
        val mine = playlist.videoIds.mapNotNull { songs[it] }.distinctBy { it.videoId }
        val name = playlist.title.trim().take(MAX_TEXT)
        val cover = playlist.thumbnail.safeCover()
        SourcePlaylist(
            name = name,
            songs = mine.map { SourceSong(it.title, it.artistName.orEmpty(), it.albumName, it.durationSeconds) },
            cover = cover ?: mine.firstNotNullOfOrNull { it.thumbnails },
            exact = ImportData(songs = mine, playlists = listOf(ImportPlaylist(name, cover, mine.map { it.videoId }))),
        )
    }
}

private fun SongEntity.toShared() =
    ImportSong(
        videoId = videoId,
        title = title,
        artistName = artistName,
        artistId = artistId,
        albumName = albumName,
        albumId = albumId,
        duration = duration,
        durationSeconds = durationSeconds,
        isExplicit = isExplicit,
        thumbnails = thumbnails.safeCover(),
        videoType = MusicVideoType.normalize(videoType).orEmpty(),
    )

private fun ImportSong.checked() =
    copy(
        title = title.trim().take(MAX_TEXT),
        artistName = artistName?.take(20)?.map { it.take(MAX_TEXT) },
        artistId = artistId?.take(20)?.takeIf { ids -> ids.all { CHANNEL_ID.matches(it) } },
        albumName = albumName?.take(MAX_TEXT),
        albumId = albumId?.takeIf { CHANNEL_ID.matches(it) },
        duration = duration.take(12),
        durationSeconds = durationSeconds.coerceIn(0, 24 * 60 * 60),
        thumbnails = thumbnails.safeCover(),
    )

private fun String?.safeCover(): String? =
    this?.takeIf { url ->
        val host = COVER_URL.find(url)?.groupValues?.get(1)?.lowercase() ?: return@takeIf false
        url.length < 1_000 && COVER_HOSTS.any { host == it || host.endsWith(".$it") }
    }
