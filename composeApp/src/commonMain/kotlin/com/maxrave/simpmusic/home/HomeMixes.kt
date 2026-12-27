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


package com.maxrave.simpmusic.home

import com.maxrave.domain.data.entities.SongEntity
import kotlinx.datetime.LocalDate
import kotlin.random.Random

// Added for Joseo: what Home proposes, worked out of the listener's own songs. No network here.

/** A mix that changes every day: a style or an artist of the listener's, and what is like it. */
data class DailyMix(
    val id: String,
    /** The style's name, or the artist's. */
    val title: String,
    /** The artist it is built round; null for a style. */
    val channelId: String?,
    /** Who else is in it, most heard first. Empty for an artist's mix until their page is known. */
    val artists: List<String>,
    /** The listener's own songs in it, in today's order. */
    val songs: List<SongEntity>,
)

private val STAND_IN =
    Regex(
        "karaoke|made (popular|famous) by|originally (performed|recorded|by)|in the style of|tribute|\\[(vocal|instrumental) version]|sing.?along|as made famous",
        RegexOption.IGNORE_CASE,
    )

/** A karaoke or tribute recording, which comes along in many imported lists and nobody wants a mix of. */
internal fun SongEntity.isStandIn(): Boolean =
    STAND_IN.containsMatchIn(title) || artistName.orEmpty().any { STAND_IN.containsMatchIn(it) }

private val SongEntity.artist: String?
    get() = artistName?.firstOrNull()?.trim()?.ifBlank { null }

private val SongEntity.artistKey: String?
    get() = artistId?.firstOrNull()?.takeIf { it.startsWith("UC") } ?: artist?.lowercase()

/** At most [perArtist] songs of each artist, keeping the order. */
internal fun List<SongEntity>.spread(perArtist: Int = 1): List<SongEntity> {
    val seen = HashMap<String?, Int>()
    return filter { song -> seen.merge(song.artistKey) <= perArtist }
}

private fun HashMap<String?, Int>.merge(key: String?): Int = ((this[key] ?: 0) + 1).also { this[key] = it }

/**
 * The songs whose mixes Home offers, one per artist: the last ones heard first, then today's pick out of
 * the most played and the liked, so the shelf is not the same every day.
 */
internal fun inspiringSongs(
    recent: List<SongEntity>,
    mostPlayed: List<SongEntity>,
    liked: List<SongEntity>,
    today: LocalDate,
    count: Int = INSPIRING,
): List<SongEntity> {
    val random = Random(today.toEpochDays().toLong())
    return (
        recent.filterNot { it.isStandIn() }.spread().take(count / 3) +
            mostPlayed.filterNot { it.isStandIn() }.shuffled(random).spread().take(count / 3) +
            liked.filterNot { it.isStandIn() }.sortedBy { it.videoId }.shuffled(random)
    ).distinctBy { it.videoId }.spread().take(count)
}

/**
 * Today's mixes out of [taste], the listener's songs with the most heard first: up to [STYLES] styles,
 * by what YouTube says of the songs already played, and then artists. The same all day.
 */
internal fun dailyMixes(
    taste: List<SongEntity>,
    today: LocalDate,
    count: Int = DAILY_MIXES,
): List<DailyMix> {
    val random = Random(today.toEpochDays().toLong())
    val songs = taste.distinctBy { it.videoId }.filterNot { it.isStandIn() }

    val styles = mutableListOf<DailyMix>()
    songs
        .flatMap { song -> song.genres.orEmpty().distinctBy { it.id }.map { it to song } }
        .groupBy({ it.first.id }, { it })
        .map { (id, pairs) -> Triple(id, pairs.first().first.label, pairs.map { it.second }) }
        .filter { (_, _, own) -> own.size >= STYLE_SONGS && own.spread().size >= STYLE_ARTISTS }
        .sortedByDescending { it.third.size }
        .take(STYLES * 3)
        .shuffled(random)
        .forEach { (id, label, own) ->
            val ids = own.map { it.videoId }.toSet()
            // Two names for the same songs would be the same mix twice.
            val repeats = styles.any { mix -> mix.songs.count { it.videoId in ids } * 2 > minOf(mix.songs.size, ids.size) }
            if (styles.size < STYLES && !repeats) {
                styles += DailyMix("style:$id", label, null, own.mapNotNull { it.artist }.distinct(), own.shuffled(random).take(OWN_SONGS))
            }
        }

    val artists =
        songs
            .filter { song -> song.artistId?.firstOrNull()?.startsWith("UC") == true && song.artist != null }
            .groupBy { it.artistId!!.first() }
            .filterValues { it.size >= ARTIST_SONGS }
            .entries
            .sortedByDescending { it.value.size }
            .take(ARTIST_POOL)
            .shuffled(random)
            .take(count - styles.size)
            .map { (channelId, own) -> DailyMix("artist:$channelId", own.first().artist!!, channelId, emptyList(), own.shuffled(random).take(OWN_SONGS)) }

    // Styles and artists in turn.
    return (0 until maxOf(styles.size, artists.size)).flatMap { listOfNotNull(styles.getOrNull(it), artists.getOrNull(it)) }
}

/** [count] songs by different artists to ask YouTube for more like them, out of the first [from] of these. */
internal fun List<SongEntity>.seeds(
    random: Random = Random.Default,
    count: Int = 3,
    from: Int = 60,
): List<String> {
    val songs = filterNot { it.isStandIn() }.ifEmpty { this }.take(from).shuffled(random)
    return (songs.spread() + songs).distinctBy { it.videoId }.take(count).map { it.videoId }
}

private const val INSPIRING = 12
private const val DAILY_MIXES = 8
private const val STYLES = 3
private const val STYLE_SONGS = 5
private const val STYLE_ARTISTS = 3
private const val ARTIST_SONGS = 3
private const val ARTIST_POOL = 30
private const val OWN_SONGS = 20
