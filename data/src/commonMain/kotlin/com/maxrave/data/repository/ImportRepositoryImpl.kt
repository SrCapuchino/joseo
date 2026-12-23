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

package com.maxrave.data.repository

import com.maxrave.data.db.datasource.LocalDataSource
import com.maxrave.data.parser.search.parseSearchSong
import com.maxrave.data.parser.search.parseSearchVideo
import com.maxrave.domain.data.entities.LocalPlaylistEntity
import com.maxrave.domain.data.entities.PairSongLocalPlaylist
import com.maxrave.domain.data.entities.SongEntity
import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.domain.data.model.importdata.ImportData
import com.maxrave.domain.data.model.importdata.ImportPlaylist
import com.maxrave.domain.data.model.importdata.ImportResult
import com.maxrave.domain.data.model.importdata.ImportSong
import com.maxrave.domain.data.model.importdata.LinkImportData
import com.maxrave.domain.data.model.importdata.LinkImportSong
import com.maxrave.domain.extension.now
import com.maxrave.domain.repository.ImportProgress
import com.maxrave.domain.repository.ImportRepository
import com.maxrave.domain.utils.MusicVideoType
import com.maxrave.domain.utils.toSongEntity
import com.maxrave.domain.utils.toTrack
import com.maxrave.domain.utils.trackMatchScore
import com.maxrave.kotlinytmusicscraper.YouTube
import com.maxrave.logger.Logger
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.math.abs

private const val TAG = "ImportRepositoryImpl"

/**
 * How many songs go into one transaction.
 *
 * No DAO method takes a list and there is no ambient transaction, so writing 10,000 songs one at a
 * time means 10,000 commits. Batching is the whole performance story here.
 */
private const val SONG_BATCH_SIZE = 500

/**
 * How a link file is searched on YouTube Music: two songs at a time and about a hundred a minute.
 * Modified for Joseo: four at a time with no pause between them got the connection turned away.
 */
private const val MATCH_PARALLELISM = 2
private const val MATCH_GROUP_MILLIS = 1_200L

/** How long to wait each time YouTube turns the searches away, before giving up on the rest. */
private val MATCH_WAITS_MILLIS = listOf(60_000L, 180_000L, 300_000L)

/** What YouTube answers to a connection that has asked too much. */
private const val LOCAL_PLAYLISTS_READ = 1_000

/** Modified for Joseo: a search that failed on the way is asked once more after this. */
private const val RETRY_AFTER_MILLIS = 1_500L

private val REFUSAL_CODES = setOf(403, 429)

/** How far apart, in seconds, a source track and a YouTube Music result may run and still match. */
private const val MATCH_DURATION_TOLERANCE_SECONDS = 3

internal class ImportRepositoryImpl(
    private val localDataSource: LocalDataSource,
    private val youTube: YouTube,
) : ImportRepository {
    /**
     * Same posture as the Room converters: unknown keys are dropped rather than rejected, so a file
     * written by a newer converter still imports.
     */
    private val jsonFormat =
        Json {
            ignoreUnknownKeys = true
        }

    override fun import(
        json: String,
        invalidFileMessage: String,
        toLikes: Boolean,
    ): Flow<ImportProgress> =
        flow {
            emit(ImportProgress.Preparing)

            if (isLinkFile(json)) {
                importLinkFile(json, invalidFileMessage, toLikes)
                return@flow
            }

            val data =
                runCatching { jsonFormat.decodeFromString<ImportData>(json) }
                    .getOrElse { throwable ->
                        Logger.e(TAG, "import: cannot parse file - ${throwable.message}")
                        emit(ImportProgress.Error(invalidFileMessage))
                        return@flow
                    }

            // A file that parses but carries nothing is almost always the wrong file: with unknown
            // keys ignored, any JSON object decodes into an empty ImportData. Reporting that as an
            // error beats reporting a successful import of zero songs.
            if (data.songs.isEmpty() && data.playlists.isEmpty()) {
                Logger.e(TAG, "import: file has no songs and no playlists")
                emit(ImportProgress.Error(invalidFileMessage))
                return@flow
            }

            // Modified for Joseo: a playlist that is already here is completed, not repeated.
            val titles = data.songs.associate { it.videoId to it.title }
            if (toLikes) {
                write(
                    songs = data.songs.map { it.toSongEntity() },
                    playlists = emptyList(),
                    likes = data.playlists.flatMap { it.videoIds }.ifEmpty { data.songs.map { it.videoId } },
                    notFound = 0,
                    invalidFileMessage = invalidFileMessage,
                )
                return@flow
            }
            val earlier = data.playlists.associateWith { playlist -> earlierImport(playlist.title, playlist.videoIds.mapNotNull { titles[it] }) }
            write(
                songs = data.songs.map { it.toSongEntity() },
                playlists = data.playlists.filter { earlier[it] == null },
                additions = earlier.mapNotNull { (playlist, copy) -> copy?.let { PlaylistAddition(it.playlistId, playlist.videoIds.filter { id -> id in titles }) } },
                notFound = 0,
                invalidFileMessage = invalidFileMessage,
            )
        }.flowOn(Dispatchers.IO)

    /**
     * A link file names its tracks by `key` where a converted export uses `videoId`. Its playlist is
     * checked too, for a file whose songs list came out empty. Anything that does not parse as a JSON
     * object is left to the export path, which reports it exactly as before.
     */
    private fun isLinkFile(json: String): Boolean =
        runCatching {
            val root = jsonFormat.parseToJsonElement(json).jsonObject
            val song = (root["songs"] as? JsonArray)?.firstOrNull() as? JsonObject
            val playlist = (root["playlists"] as? JsonArray)?.firstOrNull() as? JsonObject
            song?.containsKey("key") == true || playlist?.containsKey("keys") == true
        }.getOrDefault(false)

    /**
     * Finds every track of a link file on YouTube Music, then writes the ones found the same way an
     * export is written. Nothing touches the database until every track has been searched, so a
     * cancelled import leaves the library as it was.
     */
    private suspend fun FlowCollector<ImportProgress>.importLinkFile(
        json: String,
        invalidFileMessage: String,
        toLikes: Boolean,
    ) {
        val data =
            runCatching { jsonFormat.decodeFromString<LinkImportData>(json) }
                .getOrElse { throwable ->
                    Logger.e(TAG, "import: cannot parse link file - ${throwable.message}")
                    emit(ImportProgress.Error(invalidFileMessage))
                    return
                }
        val songs = data.songs.distinctBy { it.key }
        if (songs.isEmpty()) {
            Logger.e(TAG, "import: link file has no songs")
            emit(ImportProgress.Error(invalidFileMessage))
            return
        }

        // Modified for Joseo: a playlist brought over before is completed, not repeated. The songs it
        // already has are not looked up again.
        val earlier =
            data.playlists.associateWith { playlist ->
                if (toLikes) null else playlist.keys.toSet().let { keys -> earlierImport(playlist.title, songs.filter { it.key in keys }.map { it.title }) }
            }
        val known = HashMap<String, ImportMatch>()
        if (toLikes) known += amongThese(songs, localDataSource.allLikedSongs().map { it.toTrack() })
        earlier.forEach { (playlist, copy) ->
            if (copy == null) return@forEach
            val keys = playlist.keys.toSet()
            known += amongThese(songs.filter { it.key in keys && it.key !in known }, copy.tracks)
        }

        // Modified for Joseo: at a walking pace, waiting when YouTube asks for a pause (see searchPaced).
        val searched =
            searchPaced(
                items = songs.filter { it.key !in known },
                parallelism = MATCH_PARALLELISM,
                groupMillis = MATCH_GROUP_MILLIS,
                waits = MATCH_WAITS_MILLIS,
                isRefusal = ::isRefusal,
                search = ::findOnYouTubeMusic,
                onProgress = { done, waiting -> emit(ImportProgress.Matching(processed = known.size + done, total = songs.size, waiting = waiting)) },
            )
        val matches = known + searched.found.mapKeys { (song, _) -> song.key }
        val unsearched = searched.unsearched.mapTo(HashSet()) { it.key }
        Logger.i(TAG, "import: link file, ${matches.size} of ${songs.size} tracks found, ${searched.failures} failed, ${unsearched.size} not searched")

        // Every search failing means YouTube Music could not be reached, not that nothing exists
        // there; saying "N songs not found" would send the user looking in the wrong place.
        if (matches.isEmpty() && searched.failures + unsearched.size == songs.size) {
            emit(ImportProgress.Error(searched.lastFailure?.message ?: invalidFileMessage))
            return
        }

        write(
            songs = matches.values.map { it.track }.distinctBy { it.videoId }.map { it.toSongEntity() },
            // A playlist none of whose tracks were found would only be an empty shell.
            playlists =
                data.playlists.filter { !toLikes && earlier[it] == null }.mapNotNull { playlist ->
                    val videoIds = playlist.keys.mapNotNull { matches[it]?.track?.videoId }
                    if (videoIds.isEmpty()) {
                        null
                    } else {
                        ImportPlaylist(title = playlist.title, thumbnail = playlist.thumbnail, videoIds = videoIds)
                    }
                },
            additions =
                earlier.mapNotNull { (playlist, copy) ->
                    copy ?: return@mapNotNull null
                    PlaylistAddition(copy.playlistId, playlist.keys.mapNotNull { matches[it]?.track?.videoId })
                },
            likes =
                if (toLikes) data.playlists.flatMap { it.keys }.ifEmpty { songs.map { it.key } }.mapNotNull { matches[it]?.track?.videoId } else null,
            notFound = songs.size - matches.size - unsearched.size,
            // Modified for Joseo
            missing = songs.filter { it.key !in matches && it.key !in unsearched }.map { song -> listOfNotNull(song.title, song.artistName?.joinToString()).joinToString(" · ") },
            unsearched = unsearched.size,
            doubtful =
                songs.mapNotNull { song ->
                    val match = matches[song.key]?.takeIf { !it.sure } ?: return@mapNotNull null
                    listOfNotNull(match.track.title, match.track.artists?.joinToString { it.name }).joinToString(" · ")
                },
            invalidFileMessage = invalidFileMessage,
        )
    }

    /** Added for Joseo: which of [songs] are surely one of [tracks], so they need no search. */
    private fun amongThese(
        songs: List<LinkImportSong>,
        tracks: List<Track>,
    ): Map<String, ImportMatch> {
        val byWord = HashMap<String, MutableList<Track>>()
        tracks.forEach { track -> foldedWords(track.title).toSet().forEach { byWord.getOrPut(it) { mutableListOf() } += track } }
        return songs
            .mapNotNull { song ->
                val near = foldedWords(song.title).flatMap { byWord[it].orEmpty() }.distinctBy { it.videoId }
                findImportMatch(song.title, linkImportArtists(song.artistName), song.durationSeconds, near)?.takeIf { it.sure }?.let { song.key to it }
            }.toMap()
    }

    /** Added for Joseo: the user's own copy of the playlist [name] from an earlier import, if there is one. */
    private suspend fun earlierImport(
        name: String,
        songs: List<String>,
    ): EarlierImport? {
        val source = songKeys(songs)
        val title = foldedWords(name)
        // The same name first, then the longest.
        val mine = localDataSource.getAllLocalPlaylists(LOCAL_PLAYLISTS_READ, 0).sortedWith(compareBy({ foldedWords(it.title) != title }, { -(it.tracks?.size ?: 0) }))
        for (copy in mine) {
            val tracks = copy.tracks.orEmpty().distinct().chunked(SONG_BATCH_SIZE).flatMap { localDataSource.getSongByListVideoIdFull(it) }
            if (isEarlierImport(source, songKeys(tracks.map { it.title }), foldedWords(copy.title) == title)) return EarlierImport(copy.id, tracks.map { it.toTrack() })
        }
        return null
    }

    /**
     * Modified for Joseo: songs with the title as given, songs with the bare title, then videos, since
     * some tracks exist on YouTube Music only as an upload. The first sure match ends it, so most songs
     * cost one search; what is left is settled with the best of everything seen. Success with null means
     * searched and not found; failure means a search did not complete.
     */
    private suspend fun findOnYouTubeMusic(song: LinkImportSong): Result<ImportMatch?> {
        val artists = linkImportArtists(song.artistName)
        val artist = artists.firstOrNull().orEmpty()
        val full = "${song.title} $artist".trim()
        val plain = "${plainTitle(song.title)} $artist".trim()
        val seen = mutableListOf<Track>()
        var doubtful: ImportMatch? = null
        for ((query, video) in listOf(full to false, plain to false, plain to true).distinct()) {
            val found = searchTracks(query, video).getOrElse { return Result.failure(it) }
            seen += found
            val match = findImportMatch(song.title, artists, song.durationSeconds, found)
            if (match?.sure == true) return Result.success(match)
            doubtful = doubtful ?: match
        }
        return Result.success(doubtful ?: findOtherVersion(song.title, artists, seen))
    }

    /** One search, asked again once when it fails for anything but YouTube turning us away. */
    private suspend fun searchTracks(
        query: String,
        video: Boolean,
    ): Result<List<Track>> {
        suspend fun ask() =
            youTube
                .search(query, if (video) YouTube.SearchFilter.FILTER_VIDEO else YouTube.SearchFilter.FILTER_SONG)
                .mapCatching { result ->
                    if (video) parseSearchVideo(result).map { it.toTrack() } else parseSearchSong(result).map { it.toTrack() }
                }
        val first = ask()
        if (first.isSuccess || isRefusal(first.exceptionOrNull())) return first
        delay(RETRY_AFTER_MILLIS)
        return ask()
    }

    private fun isRefusal(error: Throwable?) = (error as? ResponseException)?.response?.status?.value in REFUSAL_CODES

    /**
     * Writes songs in batches, then one local playlist per entry. Shared by both kinds of file: an
     * export reaches here unchanged, a link file once its tracks have been found.
     */
    private suspend fun FlowCollector<ImportProgress>.write(
        songs: List<SongEntity>,
        playlists: List<ImportPlaylist>,
        notFound: Int,
        invalidFileMessage: String,
        missing: List<String> = emptyList(),
        unsearched: Int = 0,
        doubtful: List<String> = emptyList(),
        additions: List<PlaylistAddition> = emptyList(),
        likes: List<String>? = null,
    ) {
        runCatching {
            val songIds = songs.mapTo(HashSet()) { it.videoId }
            val total = songs.size

            var written = 0
            songs.chunked(SONG_BATCH_SIZE).forEach { chunk ->
                localDataSource.insertSongs(chunk)
                written += chunk.size
                emit(ImportProgress.Importing(processed = written, total = total))
            }

            var playlistsCreated = 0
            var skippedEntries = 0
            playlists.forEach { playlist ->
                // Dropping ids with no song row is what keeps the foreign key on
                // pair_song_local_playlist satisfied; positions are then taken from the index
                // in the filtered list so they stay contiguous from 0.
                val videoIds = playlist.videoIds.filter { it in songIds }
                skippedEntries += playlist.videoIds.size - videoIds.size
                val playlistId =
                    localDataSource.insertLocalPlaylistWithTracks(
                        localPlaylist = playlist.toLocalPlaylistEntity(videoIds),
                        videoIds = videoIds,
                    )
                if (playlistId != -1L) playlistsCreated++
            }

            // Modified for Joseo: the missing songs go to the end of the playlist that was already there.
            // Read again: the search takes minutes and the user may have changed it meanwhile.
            var added = 0
            additions.forEach { (playlistId, found) ->
                val playlist = localDataSource.getLocalPlaylist(playlistId) ?: return@forEach
                val videoIds = found.distinct() - playlist.tracks.orEmpty().toSet()
                if (videoIds.isEmpty()) return@forEach
                added += videoIds.size
                val tracks = playlist.tracks.orEmpty()
                val addedAt = now()
                videoIds.forEachIndexed { index, videoId ->
                    localDataSource.insertPairSongLocalPlaylist(
                        PairSongLocalPlaylist(playlistId = playlist.id, songId = videoId, position = tracks.size + index, inPlaylist = addedAt),
                    )
                }
                localDataSource.updateLocalPlaylistTracks(tracks + videoIds, playlist.id)
            }

            // Modified for Joseo: straight to the likes, in the order the list had.
            val liked = likes?.let { ids -> localDataSource.likeInOrder(ids.filter { it in songIds }) }

            ImportResult(
                playlistsCreated = playlistsCreated,
                songsImported = written,
                skippedEntries = skippedEntries,
                notFound = notFound,
                missing = missing,
                unsearched = unsearched,
                doubtful = doubtful,
                added = if (additions.isEmpty()) null else added,
                liked = liked,
            )
        }.onSuccess { result ->
            Logger.i(TAG, "import: ${result.copy(missing = emptyList(), doubtful = emptyList())}")
            emit(ImportProgress.Success(result))
        }.onFailure { throwable ->
            Logger.e(TAG, "import: failed while writing - ${throwable.message}")
            emit(ImportProgress.Error(throwable.message ?: invalidFileMessage))
        }
    }
}

/** Added for Joseo. */
private class EarlierImport(
    val playlistId: Long,
    val tracks: List<Track>,
)

/** Added for Joseo: songs to put in a playlist that already exists. */
private data class PlaylistAddition(
    val playlistId: Long,
    val videoIds: List<String>,
)

/**
 * The artists of a link song as separate names. Spotify albums and Apple Music give the whole
 * credit as one string ("KAROL G, Judeline & rusowsky"), which [trackMatchScore] would compare as
 * one name and reject against a YouTube result crediting each artist on its own. Split the way the
 * LRCLIB matcher splits its artist field.
 */
internal fun linkImportArtists(artistName: List<String>?): List<String> =
    artistName
        .orEmpty()
        .flatMap { credit -> credit.split(',', '&') }
        .map { it.trim() }
        .filter { it.isNotEmpty() }

// Modified for Joseo: "(feat. X)" on one side is "(con X)" on the other, since YouTube Music translates it.
private val BRACKETED_CREDIT = Regex("""\s*[(\[](?:feat|ft|featuring|with|con)\b[^)\]]*[)\]]""", RegexOption.IGNORE_CASE)

internal fun String.withoutCredit(): String = replace(BRACKETED_CREDIT, "").ifBlank { this }

/**
 * The YouTube Music result that is the same recording as a source track, or null. The rule the
 * lyrics and canvas lookups use: lengths within [MATCH_DURATION_TOLERANCE_SECONDS] when both are
 * known, and [trackMatchScore] above 0 (same version, close title, a shared artist). The best score
 * wins; ties keep YouTube's own order. Never the top hit by default: a wrong song in an imported
 * playlist is worse than a missing one.
 */
internal fun pickLinkImportMatch(
    title: String,
    artists: List<String>,
    durationSeconds: Int,
    candidates: List<Track>,
): Track? =
    candidates
        .filter { candidate ->
            val candidateSeconds = candidate.durationSeconds ?: 0
            durationSeconds <= 0 || candidateSeconds <= 0 ||
                abs(candidateSeconds - durationSeconds) <= MATCH_DURATION_TOLERANCE_SECONDS
        }.map { candidate ->
            candidate to trackMatchScore(title.withoutCredit(), artists, candidate.title.withoutCredit(), candidate.artists.orEmpty().map { it.name })
        }.filter { (_, score) -> score > 0f }
        .maxByOrNull { (_, score) -> score }
        ?.first

/**
 * Mirrors `Track.toSongEntity()`, filling the runtime-only columns with the values an imported
 * track starts life with: not liked, never played, not downloaded, available.
 *
 * [ImportSong.artistId] is kept only when it lines up one-to-one with [ImportSong.artistName].
 * `SongEntity.toTrack()` walks the name list and indexes into the id list, so a non-null id list
 * that is shorter would be read past its end.
 *
 * [ImportSong.videoType] arrives from a file this app did not write, so it is normalized rather
 * than trusted: a real `MUSIC_VIDEO_TYPE_*` is kept, anything else becomes the empty "unknown"
 * the column already uses, and the playback path fills it in from the API on first play.
 */
private fun ImportSong.toSongEntity(): SongEntity =
    SongEntity(
        videoId = videoId,
        albumId = albumId,
        albumName = albumName,
        artistId = artistId?.takeIf { it.size == (artistName?.size ?: 0) },
        artistName = artistName,
        duration = duration,
        durationSeconds = durationSeconds,
        isAvailable = true,
        isExplicit = isExplicit,
        likeStatus = "",
        thumbnails = thumbnails,
        title = title,
        videoType = MusicVideoType.normalize(videoType) ?: "",
        category = null,
        resultType = null,
        liked = false,
        totalPlayTime = 0,
        downloadState = 0,
    )

/**
 * Imported playlists are local-only: no YouTube id, no sync state, nothing to download yet.
 *
 * [videoIds] is the already-filtered track list, written to the `tracks` column once rather than
 * updated per track.
 */
private fun ImportPlaylist.toLocalPlaylistEntity(videoIds: List<String>): LocalPlaylistEntity =
    LocalPlaylistEntity(
        title = title,
        thumbnail = thumbnail,
        tracks = videoIds,
    )
