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
import com.maxrave.domain.utils.trackMatchScore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.abs
import kotlin.time.Duration.Companion.hours
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** What is known of the song that cannot be played. */
internal class WantedSong(
    val title: String,
    val artists: List<String>,
    val album: String?,
    val seconds: Int,
)

/**
 * Plays the same recording from another upload when YouTube does not offer the song's own here.
 *
 * A song like that never played, however often it was tapped, while the same music sat one search away
 * as a video: that is what the owner did by hand with "Alice's Theme" (2026-12-29). The song keeps its
 * place, name and cover, only the sound comes from the other one.
 *
 * At most two searches and [MOST_TRIED] uploads per song. What came of it is remembered while the app
 * runs, so a song played again goes straight to its stand-in, and one without any is not searched twice.
 */
internal class StandIns<T>(
    private val search: suspend (query: String, videos: Boolean) -> List<Track>,
    private val play: suspend (videoId: String) -> Result<T>,
    private val clock: TimeSource = TimeSource.Monotonic,
) {
    private val oneAtATime = Mutex()
    private val found = LinkedHashMap<String, String>()
    private val none = HashMap<String, TimeMark>()

    /** The stand-in's answer and its id, or null when the song has none. */
    suspend fun forSong(
        videoId: String,
        song: WantedSong,
    ): Pair<String, T>? =
        oneAtATime.withLock {
            if (none[videoId]?.hasNotPassedNow() == true) return@withLock null
            found[videoId]?.let { known ->
                play(known).getOrNull()?.let { return@withLock known to it }
                found.remove(videoId)
            }
            var reached = false
            val query = (listOf(plainTitle(song.title)) + song.artists.take(1)).joinToString(" ")
            for (videos in listOf(false, true)) {
                val results =
                    try {
                        search(query, videos).also { reached = true }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        continue
                    }
                for (track in standInsFor(videoId, song, results, videos)) {
                    val answer = play(track.videoId).getOrNull() ?: continue
                    if (found.size >= REMEMBERED) found.remove(found.keys.first())
                    found[videoId] = track.videoId
                    return@withLock track.videoId to answer
                }
            }
            // Searches that failed say nothing about the song.
            if (reached) none[videoId] = clock.markNow() + NONE_FOR
            null
        }

    private companion object {
        const val REMEMBERED = 200
        val NONE_FOR = 6.hours
    }
}

/**
 * The uploads that are the same recording, best first. The length has to agree to [SAME_SECONDS]: what
 * plays instead of a song the user picked must be that song. A song's own artist has to be there too; an
 * uploader's name says nothing, so for a video the artist or the album may be in its title instead.
 */
internal fun standInsFor(
    videoId: String,
    song: WantedSong,
    results: List<Track>,
    videos: Boolean,
): List<Track> {
    if (song.seconds <= 0) return emptyList()
    val title = foldedWords(plainTitle(song.title))
    val versions = versionsNamed(song.title)
    return results
        .filter { it.videoId != videoId && abs((it.durationSeconds ?: 0) - song.seconds) <= SAME_SECONDS }
        .mapNotNull { track ->
            val names = track.artists.orEmpty().map { it.name }
            val strict = if (song.artists.isEmpty()) 0f else trackMatchScore(song.title, song.artists, track.title, names)
            val score =
                when {
                    strict > 0f -> strict
                    !videos || versionsNamed(track.title) != versions -> 0f
                    !foldedWords(track.title).holds(title) -> 0f
                    sharesArtist(song.artists, names, track.title) || song.album.isNamedIn(track.title) -> 0.5f
                    else -> 0f
                }
            if (score > 0f) track to score else null
        }.sortedByDescending { it.second }
        .map { it.first }
        .take(if (videos) MOST_TRIED - 1 else 1)
}

private fun String?.isNamedIn(title: String): Boolean = this != null && foldedWords(title).holds(foldedWords(plainTitle(this)))

/** Whether [words] come in a row in this title. */
private fun List<String>.holds(words: List<String>): Boolean = words.isNotEmpty() && windowed(words.size).any { it == words }

/** The recordings a title names, plus the ways of saying that somebody else plays it. */
private fun versionsNamed(title: String): Set<String> =
    foldedWords(title).mapNotNullTo(HashSet()) { word -> VERSIONS[word] ?: word.takeIf { it in PLAYED_BY_OTHERS } }

private val PLAYED_BY_OTHERS =
    setOf("piano", "guitar", "guitarra", "violin", "ukulele", "drum", "drums", "bass", "tutorial", "lesson", "reaction", "loop", "hour", "hours", "epic", "8bit")

private const val SAME_SECONDS = 3
private const val MOST_TRIED = 3
