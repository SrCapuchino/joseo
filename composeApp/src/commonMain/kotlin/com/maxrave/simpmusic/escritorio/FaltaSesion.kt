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

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maxrave.domain.manager.DataStoreManager
import com.maxrave.domain.repository.LibrarySyncHostRepository
import com.maxrave.simpmusic.Platform
import com.maxrave.simpmusic.expect.ui.LoginSyncDialog
import com.maxrave.simpmusic.getPlatform
import com.maxrave.simpmusic.ui.theme.typo
import kotlinx.coroutines.flow.MutableStateFlow
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.pc_close
import simpmusic.composeapp.generated.resources.sign_in_needed
import simpmusic.composeapp.generated.resources.sign_in_needed_here
import simpmusic.composeapp.generated.resources.sign_in_needed_paired
import simpmusic.composeapp.generated.resources.sign_in_needed_phone
import simpmusic.composeapp.generated.resources.sign_in_needed_text

/**
 * A song that fails with nobody signed in: YouTube turns it down for the missing login, which "timed out,
 * check your connection" does not say. Every song would fail the same way until there is one.
 */
object SignInNeeded {
    private var signedOut = false
    internal val asking = MutableStateFlow(false)

    internal fun onSession(signedIn: Boolean) {
        signedOut = !signedIn
        if (signedIn) asking.value = false
    }

    /** True when it takes care of telling the user. */
    fun onSongFailed(): Boolean {
        if (signedOut) asking.value = true
        return signedOut
    }
}

@Composable
fun SignInNeededHost(onSignIn: () -> Unit) {
    val settings: DataStoreManager = koinInject()
    val asking by SignInNeeded.asking.collectAsStateWithLifecycle()
    var withPhone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        settings.loggedIn.collect {
            SignInNeeded.onSession(it == DataStoreManager.TRUE)
            if (it == DataStoreManager.TRUE) withPhone = false
        }
    }
    if (withPhone) LoginSyncDialog(onDismiss = { withPhone = false })
    if (!asking) return

    val desktop = getPlatform() == Platform.Desktop
    // A paired phone sends its session over that connection, with no code to scan.
    val paired = desktop && koinInject<LibrarySyncHostRepository>().state.collectAsStateWithLifecycle().value.isPaired
    val close = { SignInNeeded.asking.value = false }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(Res.string.sign_in_needed), style = typo().titleSmall) },
        text = {
            Text(
                stringResource(Res.string.sign_in_needed_text) +
                    if (paired) "\n\n" + stringResource(Res.string.sign_in_needed_paired) else "",
                style = typo().bodyMedium,
            )
        },
        confirmButton = {
            if (desktop && !paired) {
                TextButton(onClick = {
                    close()
                    withPhone = true
                }) { Text(stringResource(Res.string.sign_in_needed_phone), color = LocalContentColor.current) }
            }
            TextButton(onClick = {
                close()
                onSignIn()
            }) { Text(stringResource(Res.string.sign_in_needed_here), color = LocalContentColor.current) }
        },
        dismissButton = {
            TextButton(onClick = close) { Text(stringResource(Res.string.pc_close), color = LocalContentColor.current) }
        },
    )
}
