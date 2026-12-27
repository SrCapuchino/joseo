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
package com.maxrave.simpmusic.sala

import com.maxrave.data.listentogether.ListenTogetherPlaybackBridge
import com.maxrave.data.listentogether.ListenTogetherRepositoryImpl
import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.domain.data.player.GenericMediaItem
import com.maxrave.domain.data.player.GenericMediaMetadata
import com.maxrave.domain.data.player.GenericPlaybackParameters
import com.maxrave.domain.manager.DataStoreManager
import com.maxrave.domain.mediaservice.handler.ControlState
import com.maxrave.domain.mediaservice.handler.MediaPlayerHandler
import com.maxrave.domain.mediaservice.handler.PlayerEvent
import com.maxrave.domain.mediaservice.handler.QueueData
import com.maxrave.domain.mediaservice.handler.RepeatState
import com.maxrave.domain.mediaservice.handler.SimpleMediaState
import com.maxrave.domain.mediaservice.player.MediaPlayerInterface
import com.maxrave.domain.repository.AnalyticsRepository
import com.maxrave.domain.repository.HomeRepository
import com.maxrave.domain.repository.SearchRepository
import com.maxrave.domain.repository.SongRepository
import com.maxrave.domain.utils.Resource
import com.maxrave.domain.utils.toSongEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.simpmusic.listentogether.ListenTogetherClient
import org.simpmusic.listentogether.ListenTogetherSession
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import kotlin.math.abs
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Added for Joseo: two whole rooms' worth of code against the real server, with players that only keep
 * a list. It opens a room on somebody else's server, so it runs by hand: take the `@Ignore` off.
 */
class SalaLiveTest {
    @Ignore
    @Test
    fun twoPhonesShareOneQueue() =
        runBlocking {
            val ana = Phone("ana")
            // Leo's phone takes a while to start each song and to move inside one.
            val leo = Phone("leo", startsAfter = 900)
            try {
                ana.sala.open("Ana")
                val code = eventually("room") { ana.sala.state.value.code }
                eventually("filled by itself") { ana.ahead().takeIf { it.size >= 8 } }
                assertTrue(ana.player.playWhenReady, "the room should sound by itself")

                leo.sala.join(code, "Leo")
                eventually("same song") { (leo.playing() == ana.playing() && leo.playing() != null).ifTrue() }
                eventually("same queue") { (leo.ahead() == ana.ahead()).ifTrue() }
                eventually("two members") { (leo.sala.state.value.members.size == 2 && ana.sala.state.value.members.size == 2).ifTrue() }

                leo.sala.add(listOf(song("pedida1", "Leo's")))
                eventually("asked goes first") { (ana.ahead().firstOrNull() == "pedida1" && leo.ahead() == ana.ahead()).ifTrue() }
                assertEquals("Leo", ana.sala.state.value.upcoming.first().by)
                eventually("leo sees who") { leo.sala.state.value.upcoming.firstOrNull()?.by.takeIf { it == "Leo" } }
                ana.sala.add(listOf(song("pedida2", "Ana's")))
                eventually("then the next one") { (leo.ahead().take(2) == listOf("pedida1", "pedida2")).ifTrue() }
                assertEquals(1, leo.player.loads, "adding songs must not load the playing one again")

                val before = ana.playing()
                leo.sala.skip()
                eventually("skipped for both") { (ana.playing() == "pedida1" && leo.playing() == "pedida1").ifTrue() }
                assertTrue(before != ana.playing())
                assertEquals(1, leo.player.loads, "the next song was already in line")
                leo.player.seeks = 0
                ana.sala.add(List(5) { song("listA$it", "Ana's $it") })
                leo.sala.add(List(4) { song("listL$it", "Leo's $it") })
                val turns = listOf("pedida2", "listL0", "listA0", "listL1", "listA1", "listL2", "listA2", "listL3", "listA3", "listA4")
                eventually("two playlists take turns") { (leo.ahead().take(turns.size) == turns && ana.ahead() == leo.ahead()).ifTrue() }
                repeat(6) {
                    println("OUT apart ${ana.player.position() - leo.player.position()} ms at speed ${leo.player.speed}")
                    delay(4_000)
                }
                val apart = abs(ana.player.position() - leo.player.position())
                assertTrue(apart < 450, "$apart ms apart")
                assertEquals(0, leo.player.seeks, "songs put meanwhile must not cut the sound")
                ana.player.move(100_000)
                eventually("the host moves the song") { (abs(ana.player.position() - leo.player.position()) < 2_500).ifTrue() }
                assertEquals(1, leo.player.seeks)
                leo.sala.removeMine()
                ana.sala.removeMine()
                eventually("playlists taken back") { (leo.ahead().none { it.startsWith("list") } && ana.ahead() == leo.ahead()).ifTrue() }
                leo.sala.add(listOf(song("pedida2", "Leo's")))
                eventually("one more") { (leo.ahead().firstOrNull() == "pedida2").ifTrue() }

                leo.sala.setAjustes(SalaAjustes(SalaMood.HAPPY, setOf(SalaStyle.HOUSE)))
                eventually("the mood reaches both") { (ana.sala.state.value.ajustes == leo.sala.state.value.ajustes && !leo.sala.state.value.ajustes.isEmpty).ifTrue() }
                eventually("asked stays, the rest changes") { (leo.ahead().first() == "pedida2" && leo.ahead().drop(1).all { it.startsWith("radio") } && leo.ahead().size > 5).ifTrue() }

                leo.sala.remove("pedida2")
                eventually("removed for both") { ("pedida2" !in ana.ahead() && "pedida2" !in leo.ahead()).ifTrue() }

                ana.sala.leave()
                eventually("leo takes over") { leo.sala.state.value.takeIf { it.isHost } }
                leo.sala.add(listOf(song("pedida3", "Leo's")))
                eventually("and it still works") { (leo.ahead().firstOrNull() == "pedida3").ifTrue() }
                println("OUT all good")
            } finally {
                ana.sala.leave()
                leo.sala.leave()
                delay(1_000)
            }
        }

    private fun Boolean.ifTrue(): Boolean? = takeIf { it }

    private suspend fun <T : Any> eventually(
        what: String,
        read: () -> T?,
    ): T =
        withTimeoutOrNull(12_000) {
            var value = read()
            while (value == null) {
                delay(100)
                value = read()
            }
            value
        }.also { println("OUT ${if (it == null) "TIMED OUT" else "ok"}: $what") } ?: error("never: $what")

    private class Phone(
        name: String,
        startsAfter: Long = 0,
    ) {
        val player = FakePlayer(startsAfter)
        private val store = fake<DataStoreManager> { method, _ -> if (method == "getString") flowOf("") else Unit }
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        private val session = ListenTogetherSession(ListenTogetherClient(clientVersion = "Joseo", userAgent = "Joseo/test (com.musiquita.player; JVM)"))
        private val rooms = ListenTogetherRepositoryImpl(session, scope)
        private val radio = MutableStateFlow(0)
        private val songRepository =
            fake<SongRepository> { method, _ ->
                when (method) {
                    "getLikedSongs" -> flowOf(songs(name, 15).map { it.toSongEntity() })
                    "getRadioFromEndpoint" -> flowOf(Resource.Success(ArrayList(songs("radio${radio.value++}-", 25)) to null))
                    else -> error("song repository: $method")
                }
            }
        val sala =
            Sala(
                rooms,
                ListenTogetherPlaybackBridge(rooms, session, player.handler, scope),
                player.handler,
                songRepository,
                fake<HomeRepository> { _, _ -> "RDATtest" },
                ListasDeEstilo(fake<SearchRepository> { _, _ -> flowOf(Resource.Error<Any>("none")) }, songRepository),
                fake<AnalyticsRepository> { _, _ -> flowOf(emptyList<Any>()) },
                store,
                say = {},
            )

        fun ahead() = sala.state.value.upcoming.map { it.id }

        fun playing() = player.nowPlaying.value?.mediaId
    }

    /** Every song, and every move inside one, is [startsAfter] ms late to sound. */
    private class FakePlayer(
        private val startsAfter: Long,
    ) {
        private val list = mutableListOf<GenericMediaItem>()
        private var index = -1
        private var from = 0L
        private var since = System.nanoTime()
        private var changedAt = 0L
        private var leftAt = 0L
        var loads = 0
        var seeks = 0
        var speed = 1f
            private set
        var playWhenReady = false
            set(value) {
                from = position()
                since = maxOf(since, System.nanoTime())
                field = value
                control.value = control.value.copy(isPlaying = value)
            }
        val nowPlaying = MutableStateFlow<GenericMediaItem?>(null)
        private val queue = MutableStateFlow<QueueData?>(QueueData())
        private val control = MutableStateFlow(ControlState(false, false, RepeatState.None, false, false, false, false, 1f))
        private val media = MutableStateFlow<SimpleMediaState>(SimpleMediaState.Initial)

        private fun ms() = System.nanoTime() / 1_000_000

        fun position(): Long = from + if (playWhenReady) (((System.nanoTime() - since) / 1_000_000).coerceAtLeast(0) * speed).toLong() else 0L

        /** What the player answers: for a moment after a change, where the last song was. */
        private fun told() = if (ms() - changedAt < 80) leftAt else position()

        fun move(to: Long) {
            from = to
            since = System.nanoTime() + startsAfter * 1_000_000
        }

        private fun goTo(at: Int) {
            leftAt = if (index >= 0) position() else 0
            changedAt = ms()
            index = at
            move(0)
            nowPlaying.value = list.getOrNull(at)
        }

        private fun append(items: List<GenericMediaItem>) {
            list += items
            if (index < 0 && list.isNotEmpty()) goTo(0)
        }

        private val player =
            fake<MediaPlayerInterface> { method, args ->
                when (method) {
                    "getMediaItemCount" -> list.size
                    "getCurrentPosition" -> told()
                    "getDuration" -> 180_000L
                    "getPlayWhenReady", "isPlaying" -> playWhenReady
                    "setPlayWhenReady" -> playWhenReady = args[0] as Boolean
                    "play" -> playWhenReady = true
                    "pause" -> playWhenReady = false
                    "getBufferedPercentage" -> 100
                    "seekTo" -> { seeks++; move(args[0] as Long) }
                    "getPlaybackParameters" -> GenericPlaybackParameters(speed, 1f)
                    "setPlaybackParameters" -> { from = position(); since = maxOf(since, System.nanoTime()); speed = (args[0] as GenericPlaybackParameters).speed }
                    else -> Unit
                }
            }

        @Suppress("UNCHECKED_CAST")
        val handler: MediaPlayerHandler =
            fake { method, args ->
                when (method) {
                    "getPlayer" -> player
                    "getNowPlaying" -> nowPlaying
                    "getQueueData" -> queue
                    "getControlState" -> control
                    "getSimpleMediaState" -> media
                    "currentOrderIndex" -> index
                    "removeMediaItem" -> {
                        list.removeAt(args[0] as Int)
                        queue.value = queue.value!!.let { q -> q.copy(data = q.data.copy(listTracks = q.data.listTracks.filterIndexed { i, _ -> i != args[0] })) }
                    }
                    "setQueueData" -> queue.value = QueueData(data = args[0] as QueueData.Data)
                    "loadMoreCatalog" -> {
                        val tracks = args[0] as List<Track>
                        append(tracks.map { it.item() })
                        queue.value = queue.value!!.addTrackList(tracks)
                    }
                    "clearMediaItems" -> { list.clear(); index = -1 }
                    "addMediaItem" -> {
                        loads++
                        list.clear()
                        index = -1
                        append(listOf(args[0] as GenericMediaItem))
                        playWhenReady = args[1] as Boolean
                    }
                    "addMediaItemList" -> append(args[0] as List<GenericMediaItem>)
                    "playMediaItemInMediaSource" -> goTo(args[0] as Int)
                    "onPlayerEvent" -> if (args[0] == PlayerEvent.Next && index + 1 < list.size) goTo(index + 1) else Unit
                    else -> error("handler: $method")
                }
            }

        private fun Track.item() =
            GenericMediaItem(mediaId = videoId, uri = videoId, metadata = GenericMediaMetadata(title = title, artist = artists?.firstOrNull()?.name), customCacheKey = videoId)
    }
}

private inline fun <reified T : Any> fake(crossinline answer: (method: String, args: Array<Any?>) -> Any?): T =
    Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { self, method, args ->
        when (method.name) {
            "hashCode" -> System.identityHashCode(self)
            "equals" -> self === args?.get(0)
            "toString" -> T::class.java.simpleName
            else ->
                try {
                    answer(method.name.substringBefore('-'), args ?: emptyArray())
                } catch (e: InvocationTargetException) {
                    throw e.targetException
                }
        }
    } as T
