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

package com.maxrave.domain.repository

import kotlinx.coroutines.flow.StateFlow

/** What another device of the listener's has on, playing or paused. */
data class DeviceSong(
    val videoId: String,
    val title: String,
    val artist: String,
    val cover: String?,
    val playing: Boolean,
)

/** Another device of the listener's, paired in Library sync. */
data class OtherDevice(
    val id: String,
    val name: String,
    val isComputer: Boolean,
    /** Joseo is open there and answers. */
    val open: Boolean,
    val song: DeviceSong?,
)

enum class DeviceCommand { PLAY, PAUSE, NEXT, PREVIOUS }

enum class DeviceAnswer {
    DONE,

    /** Joseo is not open there, or one of the two has no connection. */
    NO_ANSWER,

    /** One of the two is in a room, whose music is everyone's. */
    IN_A_ROOM,

    NOTHING_TO_PLAY,

    /** The song could not be put on. */
    FAILED,
}

/**
 * Listening on whichever paired device one wants: what the others have on, and taking the music from one to
 * another at the very second it was. Works away from home, through the same sealed mailbox as Library sync.
 */
interface DevicesRepository {
    val devices: StateFlow<List<OtherDevice>>

    /** The device whose music is worth offering without being asked: it plays, or it was the last one that did. */
    val offer: StateFlow<OtherDevice?>

    /** Called once; the rest of the calls do nothing. */
    fun start()

    /** A phone listens to the others only while it is on screen or has music on. */
    fun onScreen(visible: Boolean)

    /** Asks every device whether it is there, for a list that is about to be read. */
    suspend fun look()

    /** That device's music goes on here, and stops there. */
    suspend fun bringHere(id: String): DeviceAnswer

    /** The music here goes on there, and stops here once it does. */
    suspend fun sendThere(id: String): DeviceAnswer

    suspend fun command(
        id: String,
        command: DeviceCommand,
    ): DeviceAnswer

    fun dismissOffer()
}
