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

package com.maxrave.data.librarycopy

import com.maxrave.data.db.datasource.LocalDataSource
import com.maxrave.domain.data.entities.AlbumEntity
import com.maxrave.domain.data.entities.ArtistEntity
import com.maxrave.domain.data.entities.PlaylistEntity
import com.maxrave.domain.data.entities.SongEntity
import com.maxrave.domain.data.model.importdata.ImportData
import com.maxrave.domain.data.model.importdata.ImportPlaylist
import com.maxrave.domain.data.model.importdata.ImportSong
import com.maxrave.domain.manager.DataStoreManager
import com.maxrave.domain.repository.ImportProgress
import com.maxrave.domain.repository.ImportRepository
import com.maxrave.domain.repository.LibraryCopyInfo
import com.maxrave.domain.repository.LibraryCopyRepository
import com.maxrave.logger.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.buffer
import okio.use
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

private const val TAG = "LibraryCopy"
private const val OWNER_KEY = "joseo_library_copy_owner"
private const val SAVED_AT_KEY = "joseo_library_copy_saved_at"
private const val MOST_ROWS = 100_000
private const val ID_BATCH = 500
private val SAVE_EVERY = 6.hours

/** The backup rules in androidApp/src/main/res/xml name this folder: rename it there too. */
private const val FOLDER = "nube"

@Serializable
internal data class LibraryCopyFile(
    /** Which install wrote it. The file outlives an install, the settings it is compared with do not. */
    val owner: String = "",
    val savedAt: Long = 0,
    /** Every playlist, and every song named anywhere in the copy. */
    val library: ImportData = ImportData(),
    val likes: List<CopiedLike> = emptyList(),
    val artists: List<CopiedArtist> = emptyList(),
    val albums: List<CopiedAlbum> = emptyList(),
    val lists: List<CopiedList> = emptyList(),
) {
    val isEmpty get() = library.playlists.isEmpty() && likes.isEmpty() && artists.isEmpty() && albums.isEmpty() && lists.isEmpty()
}

@Serializable
internal data class CopiedLike(
    val id: String,
    val at: LocalDateTime? = null,
)

@Serializable
internal data class CopiedArtist(
    val id: String,
    val name: String,
    val image: String? = null,
    val at: LocalDateTime? = null,
)

@Serializable
internal data class CopiedAlbum(
    val id: String,
    val title: String,
    val artistIds: List<String?>? = null,
    val artists: List<String>? = null,
    val image: String? = null,
    val playlistId: String = "",
    val songs: Int = 0,
    val type: String = "",
    val year: String? = null,
    val at: LocalDateTime? = null,
)

/** A YouTube playlist the user saved. */
@Serializable
internal data class CopiedList(
    val id: String,
    val title: String,
    val author: String? = null,
    val image: String = "",
    val songs: Int = 0,
    val at: LocalDateTime? = null,
)

internal class LibraryCopyRepositoryImpl(
    private val local: LocalDataSource,
    private val importer: ImportRepository,
    private val settings: DataStoreManager,
    private val files: FileSystem,
    root: String,
) : LibraryCopyRepository {
    private val file = root.toPath() / FOLDER / "biblioteca.json"

    // Outside the folder the system copies, so a half-written file never leaves the phone.
    private val draft = root.toPath() / "biblioteca.json.tmp"
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = false
        }
    private val mutex = Mutex()

    override val savedAt: Flow<Long?> = settings.getString(SAVED_AT_KEY).map { it?.toLongOrNull()?.takeIf { time -> time > 0 } }

    override suspend fun save(now: Boolean): Boolean =
        guarded("save") {
            val enabled = settings.autoBackupEnabled.first() == DataStoreManager.TRUE
            // Asked every time the app opens, so the usual answer must not cost reading the file.
            if (!now && enabled && isRecent(savedAt.first())) return@guarded false
            val copy = read()
            if (copy != null && copy.owner != owner()) return@guarded false
            if (!enabled) {
                files.delete(file, mustExist = false)
                settings.putString(SAVED_AT_KEY, "")
                return@guarded false
            }
            val time = Clock.System.now().toEpochMilliseconds()
            val fresh = collect().copy(owner = owner(), savedAt = time)
            // An empty library is more often one that has just been lost than one emptied by hand.
            if (fresh.isEmpty) return@guarded false
            files.createDirectories(file.parent!!)
            files.sink(draft).buffer().use { it.writeUtf8(json.encodeToString(LibraryCopyFile.serializer(), fresh)) }
            files.atomicMove(draft, file)
            settings.putString(SAVED_AT_KEY, time.toString())
            Logger.i(TAG, "Saved ${fresh.library.playlists.size} playlists, ${fresh.likes.size} likes, ${fresh.artists.size} artists")
            true
        } ?: false

    override suspend fun waiting(): LibraryCopyInfo? =
        guarded("waiting") {
            read()
                ?.takeIf { !it.isEmpty && it.owner != owner() }
                ?.let { LibraryCopyInfo(it.savedAt, it.library.playlists.size + it.lists.size, it.likes.size, it.artists.size) }
        }

    override suspend fun restore(): Boolean =
        guarded("restore") {
            val copy = read() ?: return@guarded false
            if (copy.library.songs.isNotEmpty() || copy.library.playlists.isNotEmpty()) {
                // The app's own importer: it completes a playlist that is already here instead of repeating it.
                val end = importer.import(json.encodeToString(ImportData.serializer(), copy.library), "").last()
                if (end !is ImportProgress.Success) return@guarded false
            }
            copy.likes.forEach { like ->
                if (local.getSong(like.id)?.liked == false) local.updateLiked(1, like.id, like.at)
            }
            copy.artists.forEach { artist ->
                val mine = local.getArtist(artist.id)
                if (mine == null) {
                    local.insertArtist(ArtistEntity(artist.id, artist.name, artist.image, followed = true, followedAt = artist.at))
                } else if (!mine.followed) {
                    local.updateFollowed(1, artist.id)
                }
            }
            copy.albums.forEach { album ->
                val mine = local.getAlbum(album.id)
                if (mine == null) local.insertAlbum(album.toEntity()) else if (!mine.liked) local.updateAlbumLiked(1, album.id)
            }
            copy.lists.forEach { list ->
                val mine = local.getPlaylist(list.id)
                if (mine == null) local.insertPlaylist(list.toEntity()) else if (!mine.liked) local.updatePlaylistLiked(1, list.id)
            }
            // From here on it is this install's own copy.
            files.delete(file, mustExist = false)
            Logger.i(TAG, "Restored ${copy.library.playlists.size} playlists, ${copy.likes.size} likes, ${copy.artists.size} artists")
            true
        } ?: false

    override suspend fun discard() {
        guarded("discard") { files.delete(file, mustExist = false) }
    }

    private fun isRecent(time: Long?) = time != null && Clock.System.now().toEpochMilliseconds() - time in 0 until SAVE_EVERY.inWholeMilliseconds

    private suspend fun collect(): LibraryCopyFile {
        val playlists = local.getAllLocalPlaylists(MOST_ROWS, 0)
        val liked = local.getLikedSongs(MOST_ROWS, 0)
        val ids = playlists.flatMap { it.tracks.orEmpty() }.toSet() - liked.mapTo(HashSet()) { it.videoId }
        val songs = liked + ids.chunked(ID_BATCH).flatMap { local.getSongByListVideoIdFull(it) }
        return LibraryCopyFile(
            library =
                ImportData(
                    songs = songs.map { it.toCopy() },
                    // A cover picked from the gallery is a file of this phone and would point nowhere on another.
                    playlists = playlists.map { ImportPlaylist(it.title, it.thumbnail?.takeIf { url -> url.startsWith("http") }, it.tracks.orEmpty()) },
                ),
            likes = liked.map { CopiedLike(it.videoId, it.favoriteAt) },
            artists = local.getFollowedArtists(MOST_ROWS, 0).map { CopiedArtist(it.channelId, it.name, it.thumbnails, it.followedAt) },
            albums =
                local.getLikedAlbums(MOST_ROWS, 0).map {
                    CopiedAlbum(it.browseId, it.title, it.artistId, it.artistName, it.thumbnails, it.audioPlaylistId, it.trackCount, it.type, it.year, it.favoriteAt)
                },
            lists = local.getLikedPlaylists(MOST_ROWS, 0).map { CopiedList(it.id, it.title, it.author, it.thumbnails, it.trackCount, it.favoriteAt) },
        )
    }

    /** Null when there is none, or when it cannot be read: a broken copy is as good as no copy. */
    private fun read(): LibraryCopyFile? {
        if (!files.exists(file)) return null
        return try {
            json.decodeFromString(LibraryCopyFile.serializer(), files.source(file).buffer().use { it.readUtf8() })
        } catch (e: Exception) {
            Logger.w(TAG, "The copy cannot be read: ${e::class.simpleName}")
            null
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    private suspend fun owner(): String =
        settings.getString(OWNER_KEY).first()?.takeIf { it.isNotEmpty() }
            ?: Uuid.random().toString().also { settings.putString(OWNER_KEY, it) }

    /** One at a time, off the main thread. Null when it failed: a copy is never worth a crash. */
    private suspend fun <T> guarded(
        what: String,
        block: suspend () -> T,
    ): T? =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    block()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.e(TAG, "$what failed: ${e::class.simpleName} ${e.message}")
                    null
                }
            }
        }
}

private fun SongEntity.toCopy() =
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
        thumbnails = thumbnails,
        videoType = videoType,
    )

private fun CopiedAlbum.toEntity() =
    AlbumEntity(
        browseId = id,
        artistId = artistIds,
        artistName = artists,
        audioPlaylistId = playlistId,
        description = "",
        duration = null,
        durationSeconds = 0,
        thumbnails = image,
        title = title,
        trackCount = songs,
        type = type,
        year = year,
        liked = true,
        favoriteAt = at,
    )

private fun CopiedList.toEntity() =
    PlaylistEntity(id = id, author = author, thumbnails = image, title = title, trackCount = songs, liked = true, favoriteAt = at)
