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

package com.maxrave.data.devices

import com.maxrave.common.LOCAL_PLAYLIST_ID
import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.domain.data.model.searchResult.songs.Album
import com.maxrave.domain.data.model.searchResult.songs.Artist
import com.maxrave.domain.data.model.searchResult.songs.Thumbnail
import com.maxrave.domain.mediaservice.handler.PlaylistType
import com.maxrave.domain.mediaservice.handler.QueueData
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.ByteString.Companion.encodeUtf8

/*
 * What two paired devices tell each other. Each one keeps a single note, always the latest: what it has on,
 * the one thing it asks of the other, and the last thing it did for it. The queue is a note of its own,
 * written only when it changes, so taking the music over works even with the other device closed.
 */

internal val deviceJson =
    Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        coerceInputValues = true
    }

@Serializable
internal data class LiveName(
    val n: String,
    val i: String? = null,
)

@Serializable
internal data class LiveSong(
    val id: String,
    val title: String,
    val artists: List<LiveName> = emptyList(),
    val album: LiveName? = null,
    val seconds: Int? = null,
    val cover: String? = null,
    /** The player tells a song from a video by the shape of its picture. */
    val width: Int = 0,
    val height: Int = 0,
    val explicit: Boolean = false,
    val type: String? = null,
)

@Serializable
internal data class LiveQueue(
    val key: String,
    val songs: List<LiveSong>,
    val name: String? = null,
    /** Only an id that means the same on both devices: a playlist of one's own has another one there. */
    val playlistId: String? = null,
    val type: String? = null,
)

internal enum class OrderKind { PING, TAKE, PLAY, PAUSE, NEXT, PREVIOUS }

@Serializable
internal data class LiveOrder(
    val id: String,
    val kind: String,
    /** On the mailbox's clock. An order nobody was there to take must not be carried out hours later. */
    val at: Long,
)

@Serializable
internal data class LiveNote(
    /** On the mailbox's clock, when [position] was read. */
    val at: Long,
    val open: Boolean = true,
    val room: Boolean = false,
    val song: LiveSong? = null,
    val playing: Boolean = false,
    val position: Long = 0,
    val length: Long = 0,
    val queue: String? = null,
    /** Where [song] is in that queue. */
    val place: Int = 0,
    /** When this device last sounded. */
    val heardAt: Long = 0,
    val order: LiveOrder? = null,
    val done: String? = null,
    val answer: String? = null,
)

/** Where the song is by now, on the mailbox's clock. */
internal fun LiveNote.positionAt(now: Long): Long {
    if (!playing) return position
    val reached = position + (now - at).coerceAtLeast(0)
    // Past its end nothing is known: the note is old, or the next song is about to be told.
    return if (length > 0 && reached > length - END_MARGIN_MS) position else reached
}

/** Whether it can still be playing: a device that died says "playing" for ever. */
internal fun LiveNote.soundsAt(now: Long): Boolean {
    if (!playing || song == null) return false
    val left = if (length > 0) length - position else LONGEST_UNKNOWN_MS
    return now - at < left.coerceAtLeast(0) + GRACE_MS
}

private const val END_MARGIN_MS = 3_000L
private const val GRACE_MS = 90_000L
private const val LONGEST_UNKNOWN_MS = 10 * 60_000L

internal const val QUEUE_LIMIT = 400
private const val QUEUE_STEP = 100

/** Which part of a very long queue travels. It moves in steps, or every song would send it all again. */
internal fun queueWindow(
    size: Int,
    playing: Int,
): IntRange {
    if (size <= QUEUE_LIMIT) return 0 until size
    val start = (playing / QUEUE_STEP * QUEUE_STEP - QUEUE_STEP).coerceIn(0, size - 1)
    return start until minOf(size, start + QUEUE_LIMIT)
}

internal fun Track.toLiveSong(): LiveSong {
    val picture = thumbnails?.lastOrNull()
    return LiveSong(
        id = videoId,
        title = title,
        artists = artists.orEmpty().map { LiveName(it.name, it.id) },
        album = album?.let { LiveName(it.name, it.id) },
        seconds = durationSeconds,
        // A picture in this device's own storage says nothing to the other one.
        cover = picture?.url?.takeIf { it.startsWith("http") },
        width = picture?.width ?: 0,
        height = picture?.height ?: 0,
        explicit = isExplicit,
        type = videoType,
    )
}

internal fun LiveSong.toTrack(): Track =
    Track(
        album = album?.let { Album(id = it.i.orEmpty(), name = it.n) },
        artists = artists.map { Artist(id = it.i, name = it.n) },
        duration = seconds?.let { "${it / 60}:${(it % 60).toString().padStart(2, '0')}" },
        durationSeconds = seconds,
        isAvailable = true,
        isExplicit = explicit,
        likeStatus = null,
        thumbnails = cover?.let { listOf(Thumbnail(height = height, url = it, width = width)) },
        title = title,
        videoId = id,
        videoType = type,
        category = null,
        feedbackTokens = null,
        resultType = null,
    )

internal fun QueueData.Data.toLiveQueue(playing: Int): LiveQueue {
    val songs = listTracks.slice(queueWindow(listTracks.size, playing.coerceAtLeast(0))).map { it.toLiveSong() }
    val shared = playlistId?.takeUnless { it.startsWith(LOCAL_PLAYLIST_ID) }
    return LiveQueue(
        key = (shared.orEmpty() + "|" + playlistName.orEmpty() + "|" + songs.joinToString(",") { it.id }).encodeUtf8().sha256().hex().take(24),
        songs = songs,
        name = playlistName,
        playlistId = shared,
        type = playlistType?.name,
    )
}

internal fun LiveQueue.toQueueData(place: Int): QueueData.Data {
    val tracks = songs.map { it.toTrack() }
    return QueueData.Data(
        listTracks = ArrayList(tracks),
        firstPlayedTrack = tracks.getOrNull(place),
        playlistId = playlistId,
        playlistName = name,
        playlistType = PlaylistType.entries.firstOrNull { it.name == type } ?: PlaylistType.PLAYLIST,
        // It belongs to the session that asked for it. Without it the queue goes on from its last song.
        continuation = null,
    )
}

/** The queue a note speaks of, and where its song is in it. Without that queue, the song by itself. */
internal fun LiveNote.queueToPlay(sent: LiveQueue?): Pair<LiveQueue, Int>? {
    val song = song ?: return null
    if (sent != null) {
        val at = if (sent.songs.getOrNull(place)?.id == song.id) place else sent.songs.indexOfFirst { it.id == song.id }
        if (at >= 0) return sent to at
    }
    return LiveQueue(key = "", songs = listOf(song)) to 0
}
