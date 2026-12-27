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

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.maxrave.common.Config
import com.maxrave.domain.data.entities.SongEntity
import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.domain.data.model.streams.YouTubeWatchEndpoint
import com.maxrave.domain.mediaservice.handler.MediaPlayerHandler
import com.maxrave.domain.mediaservice.handler.PlaylistType
import com.maxrave.domain.mediaservice.handler.QueueData
import com.maxrave.domain.mediaservice.handler.playingId
import com.maxrave.domain.mediaservice.handler.syncUpcoming
import com.maxrave.domain.mediaservice.handler.upcomingTracks
import com.maxrave.domain.repository.HomeRepository
import com.maxrave.domain.repository.SongRepository
import com.maxrave.domain.utils.REPLAY_MIX_PLAYLIST_ID
import com.maxrave.domain.utils.Resource
import com.maxrave.domain.utils.toTrack
import com.maxrave.simpmusic.sala.ListasDeEstilo
import com.maxrave.simpmusic.sala.Sala
import com.maxrave.simpmusic.sala.SalaMezcla
import com.maxrave.simpmusic.sala.SalaStyle
import com.maxrave.simpmusic.sala.mainArtist
import com.maxrave.simpmusic.ui.icon.AllInclusive
import com.maxrave.simpmusic.ui.icon.Celebration
import com.maxrave.simpmusic.ui.icon.Explore
import com.maxrave.simpmusic.ui.icon.FitnessCenter
import com.maxrave.simpmusic.ui.icon.NewReleases
import com.maxrave.simpmusic.ui.icon.Psychology
import com.maxrave.simpmusic.ui.icon.Rainy
import com.maxrave.simpmusic.ui.icon.SentimentVerySatisfied
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.icon.Spa
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.flow_chill
import simpmusic.composeapp.generated.resources.flow_discover
import simpmusic.composeapp.generated.resources.flow_flow
import simpmusic.composeapp.generated.resources.flow_new
import simpmusic.composeapp.generated.resources.flow_sport
import simpmusic.composeapp.generated.resources.room_mood_blue
import simpmusic.composeapp.generated.resources.room_mood_focus
import simpmusic.composeapp.generated.resources.room_mood_happy
import simpmusic.composeapp.generated.resources.room_mood_party

// Added for Joseo: music that starts with one tap and does not end, after Deezer's Flow.

/**
 * The circles of the Flow row. [chip] is the code of YouTube's radio builder, which is asked for it
 * together with the listener's own songs, so a mood sounds like them.
 */
enum class FlowMood(
    val chip: String?,
    val label: StringResource,
    val icon: ImageVector,
    val from: Color,
    val to: Color,
) {
    FLOW(null, Res.string.flow_flow, SimpIcons.AllInclusive, Color(0xFFFF4F8B), Color(0xFF7B3FF2)),
    DISCOVER("RDATiX", Res.string.flow_discover, SimpIcons.Explore, Color(0xFF00C2A8), Color(0xFF0A6CD6)),
    NEW("RDATdX", Res.string.flow_new, SimpIcons.NewReleases, Color(0xFFFFB300), Color(0xFFF4511E)),
    HAPPY("RDATmb", Res.string.room_mood_happy, SimpIcons.SentimentVerySatisfied, Color(0xFFFFD54F), Color(0xFFFF8F00)),
    PARTY("RDATmY", Res.string.room_mood_party, SimpIcons.Celebration, Color(0xFFFF5FA2), Color(0xFFD5006D)),
    SPORT("RDATmZ", Res.string.flow_sport, SimpIcons.FitnessCenter, Color(0xFFFF7043), Color(0xFFC62828)),
    CHILL("RDATmX", Res.string.flow_chill, SimpIcons.Spa, Color(0xFF4DD0A6), Color(0xFF00796B)),
    BLUE("RDATmc", Res.string.room_mood_blue, SimpIcons.Rainy, Color(0xFF64B5F6), Color(0xFF3949AB)),
    FOCUS("RDATma", Res.string.room_mood_focus, SimpIcons.Psychology, Color(0xFF9FA8DA), Color(0xFF5E35B1)),
    ;

    val stationId: String get() = "flow:$name"
}

/** Which station is on, to mark it on Home. [queueId] and [name] tell whether its queue is still the one playing. */
data class StationOn(
    val id: String,
    val queueId: String,
    val name: String,
)

/** Starts the stations of Home. In a room their songs go to the room's queue. */
class Stations(
    private val songRepository: SongRepository,
    private val homeRepository: HomeRepository,
    private val handler: MediaPlayerHandler,
    private val listas: ListasDeEstilo,
    private val sala: Sala,
) {
    private val mezcla = SalaMezcla()
    private val _on = MutableStateFlow<StationOn?>(null)
    val on: StateFlow<StationOn?> = _on.asStateFlow()

    /** [taste]: the listener's songs, the most heard first. */
    suspend fun mood(
        mood: FlowMood,
        name: String,
        taste: List<SongEntity>,
    ): Boolean {
        val seeds = taste.seeds().ifEmpty { listOf(SalaStyle.POP.song) }
        val own = if (mood == FlowMood.FLOW) taste.filterNot { it.isStandIn() } else emptyList()
        // What is to be discovered cannot be what is already known.
        val known = if (mood == FlowMood.DISCOVER || mood == FlowMood.NEW) taste.map { it.videoId }.toSet() else emptySet()
        return start(mood.stationId, name, own, seeds, mood.chip, known)
    }

    suspend fun daily(mix: DailyMix): Boolean = start("daily:${mix.id}", mix.title, mix.songs, mix.songs.seeds(), null)

    suspend fun style(
        style: SalaStyle,
        name: String,
    ): Boolean {
        val tracks = withContext(Dispatchers.IO) { listas.songs(style) }.shuffled()
        // Its own list ends; this id goes on with songs like the last one.
        return play("style:${style.id}", REPLAY_MIX_PLAYLIST_ID, name, tracks, null)
    }

    /**
     * Songs of [own] with others like the [seeds] in between. With enough of its own it sounds at once,
     * and the rest joins the queue when YouTube answers, so it also works without a connection.
     */
    private suspend fun start(
        id: String,
        name: String,
        own: List<SongEntity>,
        seeds: List<String>,
        chip: String?,
        known: Set<String> = emptySet(),
    ): Boolean {
        val radioId = homeRepository.radioId(seeds.map { "RDATv$it" }, listOfNotNull(chip)) ?: return false
        val mine = own.shuffled().take(OWN_AT_ONCE).map { it.toTrack() }
        val atOnce = mine.size >= ENOUGH
        if (atOnce) play(id, radioId, name, mezcla.pick(OWN_AT_ONCE, mapOf("" to mine), emptyList(), emptySet()), null)

        val answer =
            withContext(Dispatchers.IO) {
                songRepository
                    .getRadioFromEndpoint(YouTubeWatchEndpoint(playlistId = radioId))
                    .firstOrNull { it is Resource.Success || it is Resource.Error }
            }
        val (found, continuation) = (answer as? Resource.Success)?.data ?: (emptyList<Track>() to null)
        val fresh = found.distinctBy { it.videoId }.filterNot { it.videoId in known }.ifEmpty { found }
        if (fresh.isEmpty()) return atOnce
        if (!atOnce) return play(id, radioId, name, mezcla.pick(LENGTH, if (mine.isEmpty()) emptyMap() else mapOf("" to mine), fresh, emptySet()), continuation)

        // Something else was put on while YouTube answered: its queue is not ours to change.
        if (sala.active || handler.queueData.value?.data?.let { it.playlistId == radioId && it.playlistName == name } != true) return true
        val next = handler.upcomingTracks().take(KEEP)
        val heard = setOfNotNull(handler.playingId()) + next.map { it.videoId }
        val rest = mezcla.pick(LENGTH, mapOf("" to mine), fresh, heard, next.lastOrNull()?.mainArtist())
        handler.syncUpcoming(next + rest) { it.copy(continuation = continuation) }
        return true
    }

    private suspend fun play(
        id: String,
        queueId: String,
        name: String,
        tracks: List<Track>,
        continuation: String?,
    ): Boolean {
        val first = tracks.firstOrNull() ?: return false
        if (sala.active) {
            sala.add(tracks.take(FOR_A_ROOM))
            return true
        }
        handler.reset()
        handler.setQueueData(
            QueueData.Data(
                listTracks = ArrayList(tracks),
                firstPlayedTrack = first,
                playlistId = queueId,
                playlistName = name,
                playlistType = PlaylistType.RADIO,
                continuation = continuation,
            ),
        )
        _on.value = StationOn(id, queueId, name)
        handler.loadMediaItem(first, Config.RADIO_CLICK, 0)
        return true
    }

    private companion object {
        const val OWN_AT_ONCE = 30
        const val ENOUGH = 8
        const val LENGTH = 40

        /** What follows is already being prepared by the player. */
        const val KEEP = 2
        const val FOR_A_ROOM = 5
    }
}
