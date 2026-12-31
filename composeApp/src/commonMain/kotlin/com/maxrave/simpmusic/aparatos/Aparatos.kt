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

package com.maxrave.simpmusic.aparatos

import com.maxrave.domain.repository.DeviceAnswer
import com.maxrave.domain.repository.DeviceCommand
import com.maxrave.domain.repository.DevicesRepository
import com.maxrave.domain.repository.OtherDevice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import multiplatform.network.cmptoast.ToastDuration
import multiplatform.network.cmptoast.ToastGravity
import multiplatform.network.cmptoast.showToast
import org.jetbrains.compose.resources.getString
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.devices_failed
import simpmusic.composeapp.generated.resources.devices_in_room
import simpmusic.composeapp.generated.resources.devices_no_answer
import simpmusic.composeapp.generated.resources.devices_nothing
import simpmusic.composeapp.generated.resources.devices_now_there

/** The listener's other devices for the screens: one move at a time, and a word when it does not work out. */
class Aparatos(
    private val repository: DevicesRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    val devices: StateFlow<List<OtherDevice>> = repository.devices
    val offer: StateFlow<OtherDevice?> = repository.offer

    /** The device something is being asked of. */
    private val _busy = MutableStateFlow<String?>(null)
    val busy: StateFlow<String?> = _busy.asStateFlow()

    private val _looking = MutableStateFlow(false)
    val looking: StateFlow<Boolean> = _looking.asStateFlow()

    fun start() = repository.start()

    fun onScreen(visible: Boolean) = repository.onScreen(visible)

    fun look() {
        if (_looking.value) return
        _looking.value = true
        scope.launch {
            try {
                repository.look()
            } finally {
                _looking.value = false
            }
        }
    }

    fun bringHere(device: OtherDevice) = asking(device) { repository.bringHere(device.id) }

    fun sendThere(device: OtherDevice) =
        asking(device) {
            repository.sendThere(device.id).also { if (it == DeviceAnswer.DONE) say(getString(Res.string.devices_now_there, device.name)) }
        }

    fun command(
        device: OtherDevice,
        command: DeviceCommand,
    ) = asking(device) { repository.command(device.id, command) }

    fun dismissOffer() = repository.dismissOffer()

    private fun asking(
        device: OtherDevice,
        ask: suspend () -> DeviceAnswer,
    ) {
        if (_busy.value != null) return
        _busy.value = device.id
        scope.launch {
            try {
                when (ask()) {
                    DeviceAnswer.DONE -> Unit
                    DeviceAnswer.NO_ANSWER -> say(getString(Res.string.devices_no_answer, device.name))
                    DeviceAnswer.IN_A_ROOM -> say(getString(Res.string.devices_in_room))
                    DeviceAnswer.NOTHING_TO_PLAY -> say(getString(Res.string.devices_nothing))
                    DeviceAnswer.FAILED -> say(getString(Res.string.devices_failed))
                }
            } finally {
                _busy.value = null
            }
        }
    }

    private fun say(text: String) = showToast(message = text, duration = ToastDuration.Short, gravity = ToastGravity.Bottom)
}
