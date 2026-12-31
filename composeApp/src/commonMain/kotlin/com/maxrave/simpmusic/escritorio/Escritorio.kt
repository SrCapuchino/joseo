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

package com.maxrave.simpmusic.escritorio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.maxrave.domain.manager.DataStoreManager
import com.maxrave.domain.repository.LibrarySyncHostRepository
import com.maxrave.simpmusic.Platform
import com.maxrave.simpmusic.expect.ui.LibrarySyncDialog
import com.maxrave.simpmusic.getPlatform
import com.maxrave.simpmusic.ui.component.joseo.SHELF_EDGE
import com.maxrave.simpmusic.ui.component.joseo.flatCard
import com.maxrave.simpmusic.ui.icon.Close
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.icon.Smartphone
import com.maxrave.simpmusic.ui.navigation.destination.login.LoginDestination
import com.maxrave.simpmusic.ui.theme.typo
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.pc_close
import simpmusic.composeapp.generated.resources.pc_phone_connect
import simpmusic.composeapp.generated.resources.pc_phone_connect_description
import simpmusic.composeapp.generated.resources.pc_sign_in
import simpmusic.composeapp.generated.resources.pc_sign_in_description

private const val PHONE_CARD_CLOSED = "joseo_pc_phone_card_closed"

/**
 * What a computer still lacks, on top of Home: the Google session, without which YouTube turns the songs
 * down, and a paired phone. Nothing on a phone, nor once both are there.
 */
@Composable
fun DesktopWelcome(navController: NavController) {
    if (getPlatform() != Platform.Desktop) return
    val sync: LibrarySyncHostRepository = koinInject()
    val settings: DataStoreManager = koinInject()
    val scope = rememberCoroutineScope()
    val state by sync.state.collectAsStateWithLifecycle()
    // Null until read, so neither card flashes on a computer that has it all.
    val closed by produceState<Boolean?>(null) { settings.getString(PHONE_CARD_CLOSED).collect { value = it == DataStoreManager.TRUE } }
    val signedIn by produceState<Boolean?>(null) { settings.loggedIn.collect { value = it == DataStoreManager.TRUE } }
    var pairing by remember { mutableStateOf(false) }
    // Paired once, the card has done its job; it would also show for a moment at every start.
    LaunchedEffect(state.isPaired) {
        if (state.isPaired) settings.putString(PHONE_CARD_CLOSED, DataStoreManager.TRUE)
    }

    Column {
        if (signedIn == false) {
            WelcomeCard(
                title = stringResource(Res.string.pc_sign_in),
                text = stringResource(Res.string.pc_sign_in_description),
                onClick = { navController.navigate(LoginDestination) },
            )
        }
        // One thing at a time: without the session nothing plays, so the phone waits its turn.
        if (signedIn == true && closed == false && !state.isPaired) {
            WelcomeCard(
                title = stringResource(Res.string.pc_phone_connect),
                text = stringResource(Res.string.pc_phone_connect_description),
                onClick = { pairing = true },
                onClose = { scope.launch { settings.putString(PHONE_CARD_CLOSED, DataStoreManager.TRUE) } },
            )
        }
    }
    if (pairing) LibrarySyncDialog(onDismiss = { pairing = false })
}

@Composable
private fun WelcomeCard(
    title: String,
    text: String,
    onClick: () -> Unit,
    onClose: (() -> Unit)? = null,
) {
    Row(
        modifier =
            Modifier
                .padding(horizontal = SHELF_EDGE)
                .padding(bottom = 12.dp)
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .flatCard(RoundedCornerShape(16.dp))
                .clickable(onClick = onClick)
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
            Icon(SimpIcons.Smartphone, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, style = typo().titleSmall, color = MaterialTheme.colorScheme.onBackground)
            Text(text, style = typo().bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onClose != null) {
            IconButton(onClick = onClose) {
                Icon(SimpIcons.Close, contentDescription = stringResource(Res.string.pc_close), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Spacer(Modifier.size(8.dp))
        }
    }
}

/** A mouse's right button, for what a finger opens by holding. A touch never has one. */
@Composable
fun Modifier.onRightClick(action: (() -> Unit)?): Modifier {
    val latest by rememberUpdatedState(action)
    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (event.type != PointerEventType.Press || !event.buttons.isSecondaryPressed) continue
                latest?.let {
                    event.changes.forEach { change -> change.consume() }
                    it()
                }
            }
        }
    }
}

/** What the keyboard asks of the pages, from the window that hears it (DesktopApp). */
object Teclado {
    val search = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
}
