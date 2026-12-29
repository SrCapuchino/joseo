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

import com.maxrave.common.Config
import com.maxrave.data.db.datasource.LocalDataSource
import com.maxrave.data.mapping.toTrack
import com.maxrave.domain.data.entities.SongEntity
import com.maxrave.domain.extension.now
import com.maxrave.domain.repository.AccountLikes
import com.maxrave.domain.repository.AccountLikesRepository
import com.maxrave.domain.utils.toSongEntity
import com.maxrave.kotlinytmusicscraper.YouTube
import com.maxrave.kotlinytmusicscraper.pages.NextPage
import com.maxrave.kotlinytmusicscraper.parser.getPlaylistContinuation
import com.maxrave.logger.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val TAG = "AccountLikes"

/** YouTube Music's own list of liked songs, newest first. */
private const val LIKED_MUSIC = "VLLM"

/** YouTube stops at 5,000 likes, a hundred to a page. */
private const val MAX_PAGES = 100
private val PACE = 400.milliseconds
private val RETRIES = listOf(2.seconds, 6.seconds)

internal data class LikesPage(
    val songs: List<SongEntity>,
    val next: String?,
)

/** Reads one page: the first with null, then whatever [LikesPage.next] said. Throws when it cannot. */
internal typealias LikesReader = suspend (next: String?) -> LikesPage

internal class AccountLikesRepositoryImpl(
    private val local: LocalDataSource,
    private val signedIn: suspend () -> Boolean,
    private val read: LikesReader,
) : AccountLikesRepository {
    override fun bring(): Flow<AccountLikes> =
        flow {
            if (!signedIn()) return@flow emit(AccountLikes.SignedOut)
            emit(AccountLikes.Reading(0))
            val songs = LinkedHashMap<String, SongEntity>()
            val seen = mutableSetOf<String>()
            var next: String? = null
            var whole = true
            for (page in 0 until MAX_PAGES) {
                val answer = readPatiently(next)
                if (answer == null) {
                    if (page == 0) return@flow emit(AccountLikes.NoConnection)
                    whole = false
                    break
                }
                answer.songs.forEach { if (it.videoId !in songs) songs[it.videoId] = it }
                emit(AccountLikes.Reading(songs.size))
                next = answer.next ?: break
                // The same page again would go round for ever.
                if (!seen.add(next)) break
                delay(PACE)
            }
            if (songs.isEmpty()) return@flow emit(AccountLikes.Nothing)

            val added =
                local.likeInOrder(songs.keys.toList()) { id ->
                    // Kept out of "recently added", like every song that comes in a list.
                    local.insertSong(songs.getValue(id).copy(inLibrary = Config.REMOVED_SONG_DATE_TIME))
                }
            Logger.i(TAG, "${songs.size} likes read, $added new, whole=$whole")
            emit(AccountLikes.Done(added = added, already = songs.size - added, whole = whole))
        }.flowOn(Dispatchers.IO)

    private suspend fun readPatiently(next: String?): LikesPage? {
        for (wait in RETRIES + null) {
            runCatching { return read(next) }.onFailure {
                if (it is kotlinx.coroutines.CancellationException) throw it
                Logger.w(TAG, "A page of likes failed: ${it::class.simpleName}")
            }
            delay(wait ?: break)
        }
        return null
    }
}

private const val READ_AT_ONCE = 500

internal suspend fun LocalDataSource.allLikedSongs(): List<SongEntity> {
    val all = mutableListOf<SongEntity>()
    while (true) {
        val some = getLikedSongs(READ_AT_ONCE, all.size)
        all += some
        if (some.size < READ_AT_ONCE) return all
    }
}

/** Likes the songs of [newestFirst] that are not liked yet, keeping that order, and says how many those were. */
internal suspend fun LocalDataSource.likeInOrder(
    newestFirst: List<String>,
    prepare: suspend (String) -> Unit = {},
): Int {
    val here = allLikedSongs()
    val dates = likeDates(newestFirst.distinct(), here.mapTo(HashSet()) { it.videoId }, here.mapNotNull { it.favoriteAt }.minOrNull(), now())
    dates.forEach { (id, at) ->
        prepare(id)
        updateLiked(1, id, at)
    }
    return dates.size
}

/**
 * When each new like gets dated, since YouTube gives the order but no dates. [fromYouTube] comes newest
 * first. What sits above the first one already here was liked since the last time, so it goes on top;
 * the rest goes under every like made in Joseo.
 */
internal fun likeDates(
    fromYouTube: List<String>,
    here: Set<String>,
    oldestHere: LocalDateTime?,
    now: LocalDateTime,
): Map<String, LocalDateTime> {
    val known = fromYouTube.indexOfFirst { it in here }
    val above = if (known > 0) fromYouTube.take(known) else emptyList()
    val below = fromYouTube.drop(above.size).filter { it !in here }
    val under = if (oldestHere != null && oldestHere < now) oldestHere else now
    return above.mapIndexed { i, id -> id to now.back(i) }.toMap() + below.mapIndexed { i, id -> id to under.back(i + 1) }
}

// Counted in UTC: a clock change in between would put two songs out of order.
private fun LocalDateTime.back(steps: Int): LocalDateTime = (toInstant(TimeZone.UTC) - steps.seconds).toLocalDateTime(TimeZone.UTC)

internal fun YouTube.likesReader(list: String = LIKED_MUSIC): LikesReader =
    { next ->
        val answer = customQuery(browseId = if (next == null) list else null, continuation = next, setLogin = true).getOrThrow()
        val rows =
            if (next == null) {
                val contents = answer.contents
                (
                    contents?.twoColumnBrowseResultsRenderer?.secondaryContents?.sectionListRenderer?.contents
                        ?: contents?.singleColumnBrowseResultsRenderer?.tabs?.firstOrNull()?.tabRenderer?.content?.sectionListRenderer?.contents
                ).orEmpty().firstNotNullOfOrNull { it.musicPlaylistShelfRenderer?.contents }.orEmpty().mapNotNull { it.musicResponsiveListItemRenderer }
            } else {
                answer.onResponseReceivedActions?.firstOrNull()?.appendContinuationItemsAction?.continuationItems.orEmpty()
                    .mapNotNull { it.musicResponsiveListItemRenderer }
            }
        LikesPage(
            songs = rows.mapNotNull { NextPage.fromMusicResponsiveListItemRenderer(it)?.toTrack()?.toSongEntity() },
            next = answer.getPlaylistContinuation(),
        )
    }
