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

import com.maxrave.data.librarysync.SyncCloud
import com.maxrave.data.librarysync.SyncPrefs
import com.maxrave.data.librarysync.SyncPrefsState
import com.maxrave.data.librarysync.mailboxFor
import com.maxrave.domain.mediaservice.handler.MediaPlayerHandler
import com.maxrave.domain.repository.DeviceAnswer
import com.maxrave.domain.repository.DeviceCommand
import com.maxrave.domain.repository.DeviceSong
import com.maxrave.domain.repository.DevicesRepository
import com.maxrave.domain.repository.ListenTogetherRepository
import com.maxrave.domain.repository.OtherDevice
import com.maxrave.logger.Logger
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import org.simpmusic.loginsync.MailSlot
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

private const val TAG = "Devices"

@OptIn(ExperimentalCoroutinesApi::class)
internal class DevicesRepositoryImpl(
    private val prefs: SyncPrefs,
    private val handler: MediaPlayerHandler,
    rooms: ListenTogetherRepository,
) : DevicesRepository {
    private data class Peer(
        val id: String,
        val name: String,
        val isComputer: Boolean,
        val keyHex: String,
        val phoneId: String,
    )

    private val scope =
        CoroutineScope(
            SupervisorJob() + Dispatchers.Default +
                CoroutineExceptionHandler { _, e -> Logger.e(TAG, "stopped", e) },
        )
    private val player = HandlerDevicePlayer(handler, rooms, scope)
    private val visible = MutableStateFlow(false)
    private val inUse = MutableStateFlow(false)
    private val links = MutableStateFlow<Map<Peer, DeviceLink>>(emptyMap())
    private val dismissed = MutableStateFlow<String?>(null)

    private val _devices = MutableStateFlow<List<OtherDevice>>(emptyList())
    override val devices: StateFlow<List<OtherDevice>> = _devices.asStateFlow()
    private val _offer = MutableStateFlow<OtherDevice?>(null)
    override val offer: StateFlow<OtherDevice?> = _offer.asStateFlow()

    @Volatile
    private var started = false

    override fun start() {
        if (started) return
        started = true
        scope.launch { keepLinks() }
        scope.launch { keepList() }
    }

    /** iOS builds the app again within the same process; the old one must not go on answering. */
    fun close() = scope.cancel()

    override fun onScreen(visible: Boolean) {
        this.visible.value = visible
    }

    private fun SyncPrefsState.peers(): List<Peer> =
        listOfNotNull(desktop?.let { Peer(it.desktopId, it.name, true, it.keyHex, deviceId.orEmpty()) }) +
            phones.map { Peer(it.phoneId, it.name, false, it.keyHex, it.phoneId) }

    /** On screen or with music on. Leaving either does not count until it has lasted: a rotation, a song that loads. */
    private fun awake(): Flow<Boolean> =
        combine(visible, handler.controlState.map { it.isPlaying }) { seen, playing -> seen || playing }
            .distinctUntilChanged()
            .transformLatest { busy ->
                if (!busy) delay(STAYS_AWAKE)
                inUse.value = busy
                emit(busy)
            }.onStart { emit(false) }
            .distinctUntilChanged()

    private suspend fun keepLinks() =
        combine(prefs.state.map { it.peers() }.distinctUntilChanged(), awake()) { peers, awake ->
            // A computer always listens: it is plugged in, and its phones look for it.
            peers.filter { awake || !it.isComputer }
        }.distinctUntilChanged().collectLatest { peers ->
            val open =
                peers.mapNotNull { peer ->
                    val live = mailboxFor(SyncCloud.URL, peer.keyHex, peer.phoneId, "joseo-live-v1") ?: return@mapNotNull null
                    val queues = mailboxFor(SyncCloud.URL, peer.keyHex, peer.phoneId, "joseo-queue-v1") ?: return@mapNotNull null
                    val (mine, theirs) = if (peer.isComputer) MailSlot.REQUEST to MailSlot.ANSWER else MailSlot.ANSWER to MailSlot.REQUEST
                    peer to DeviceLink(live, queues, mine, theirs, player, canStart = { !peer.isComputer || inUse.value })
                }.toMap()
            links.value = open
            coroutineScope { open.values.forEach { launch { it.run() } } }
        }

    /** Notes stop being true by themselves, so the list is looked at again now and then. */
    private fun ticks(): Flow<Unit> =
        flow {
            while (true) {
                emit(Unit)
                delay(LOOK_AGAIN)
            }
        }

    private suspend fun keepList() =
        links
            .transformLatest { open ->
                if (open.isEmpty()) {
                    emit(emptyList<Triple<Peer, DeviceLink, LiveNote?>>())
                    return@transformLatest
                }
                val each =
                    open.map { (peer, link) ->
                        combine(link.other, link.answers, ticks()) { note, _, _ -> Triple(peer, link, note) }
                    }
                combine(each) { it.toList() }.collect { emit(it) }
            }.let { notes ->
                combine(
                    notes,
                    combine(handler.controlState.map { it.isPlaying }, handler.nowPlaying) { playing, song -> playing to song?.mediaId }.distinctUntilChanged(),
                    dismissed,
                ) { list, here, dismissed -> Triple(list, here.first, dismissed) }
            }.collect { (list, playingHere, dismissed) ->
                _devices.value = list.map { (peer, link, note) -> peer.toDevice(link, note) }
                _offer.value =
                    list
                        .filter { (_, link, note) ->
                            val now = link.serverNow()
                            !playingHere && note?.song != null && note.offerKey() != dismissed &&
                                (sounds(link, note) || (note.heardAt > link.lastHeard && now - note.heardAt < STILL_FRESH.inWholeMilliseconds))
                        }.maxByOrNull { (_, _, note) -> note?.heardAt ?: 0 }
                        ?.let { (peer, link, note) -> peer.toDevice(link, note) }
            }

    private fun sounds(
        link: DeviceLink,
        note: LiveNote,
    ) = note.open && link.answers.value != false && note.soundsAt(link.serverNow())

    private fun Peer.toDevice(
        link: DeviceLink,
        note: LiveNote?,
    ) = OtherDevice(
        id = id,
        name = name,
        isComputer = isComputer,
        open = note?.open == true && link.answers.value == true,
        song =
            note?.song?.let { song ->
                DeviceSong(song.id, song.title, song.artists.joinToString(", ") { it.n }, song.cover, sounds(link, note))
            },
    )

    /** Dismissed until something else is heard there. */
    private fun LiveNote.offerKey() = "${song?.id}|$heardAt".takeUnless { playing } ?: "${song?.id}"

    override fun dismissOffer() {
        val offered = _offer.value ?: return
        dismissed.value =
            links.value.entries
                .firstOrNull { it.key.id == offered.id }
                ?.value
                ?.other
                ?.value
                ?.offerKey()
    }

    private fun link(id: String) = links.value.entries.firstOrNull { it.key.id == id }?.value

    override suspend fun look() {
        coroutineScope { links.value.values.map { async { it.ask(OrderKind.PING, LOOK_WAIT) } }.awaitAll() }
    }

    // In this repository's own scope: closing the sheet it was asked from must not stop it halfway.
    private suspend fun doing(block: suspend () -> DeviceAnswer): DeviceAnswer = scope.async { block() }.await()

    override suspend fun bringHere(id: String) = doing { link(id)?.bringHere() ?: DeviceAnswer.NO_ANSWER }

    override suspend fun sendThere(id: String) = doing { link(id)?.sendThere() ?: DeviceAnswer.NO_ANSWER }

    override suspend fun command(
        id: String,
        command: DeviceCommand,
    ) = doing {
        val kind =
            when (command) {
                DeviceCommand.PLAY -> OrderKind.PLAY
                DeviceCommand.PAUSE -> OrderKind.PAUSE
                DeviceCommand.NEXT -> OrderKind.NEXT
                DeviceCommand.PREVIOUS -> OrderKind.PREVIOUS
            }
        link(id)?.ask(kind) ?: DeviceAnswer.NO_ANSWER
    }

    private companion object {
        val STAYS_AWAKE = 15.seconds
        val LOOK_AGAIN = 30.seconds
        val LOOK_WAIT = 5.seconds
        val STILL_FRESH = 12.hours
    }
}
