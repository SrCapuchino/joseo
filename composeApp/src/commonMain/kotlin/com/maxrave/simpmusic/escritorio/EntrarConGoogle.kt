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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maxrave.domain.manager.DataStoreManager
import com.maxrave.domain.repository.BrowserCookies
import com.maxrave.domain.repository.GoogleLoginWindow
import com.maxrave.domain.repository.LibrarySyncHostRepository
import com.maxrave.logger.Logger
import com.maxrave.simpmusic.expect.ui.LoginSyncDialog
import com.maxrave.simpmusic.ui.theme.typo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.cancel
import simpmusic.composeapp.generated.resources.google_login_button
import simpmusic.composeapp.generated.resources.google_login_closed
import simpmusic.composeapp.generated.resources.google_login_failed
import simpmusic.composeapp.generated.resources.google_login_no_browser
import simpmusic.composeapp.generated.resources.google_login_rejected
import simpmusic.composeapp.generated.resources.google_login_text
import simpmusic.composeapp.generated.resources.google_login_title
import simpmusic.composeapp.generated.resources.google_login_waiting
import simpmusic.composeapp.generated.resources.sign_in_needed_paired
import simpmusic.composeapp.generated.resources.sign_in_needed_phone

/** Signing in on a computer: a Google window of Joseo's own, or the phone's session. */
@Composable
fun GoogleLoginPage(
    addAccount: suspend (BrowserCookies) -> Boolean,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val window: GoogleLoginWindow = koinInject()
    val sync: LibrarySyncHostRepository = koinInject()
    val settings: DataStoreManager = koinInject()
    val paired = sync.state.collectAsStateWithLifecycle().value.isPaired
    val scope = rememberCoroutineScope()
    val done by rememberUpdatedState(onDone)
    var signingIn by remember { mutableStateOf<Job?>(null) }
    var problem by remember { mutableStateOf<StringResource?>(null) }
    var withPhone by remember { mutableStateOf(false) }

    // The phone's session came in while this page was open.
    LaunchedEffect(Unit) {
        settings.loggedIn.map { it == DataStoreManager.TRUE }.distinctUntilChanged().drop(1).collect {
            if (it && signingIn == null) done()
        }
    }

    fun signIn() {
        problem = null
        signingIn =
            scope.launch {
                try {
                    if (!window.isAvailable()) {
                        problem = Res.string.google_login_no_browser
                        return@launch
                    }
                    val cookies = window.signIn()
                    when {
                        cookies == null -> problem = Res.string.google_login_closed
                        addAccount(cookies) -> done()
                        else -> problem = Res.string.google_login_rejected
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // The kind only: a message could carry a path of this computer.
                    Logger.w("LoginWindow", "Sign-in failed: ${e::class.simpleName}")
                    problem = Res.string.google_login_failed
                } finally {
                    signingIn = null
                }
            }
    }

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 460.dp).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(Res.string.google_login_title), style = typo().titleLarge, color = MaterialTheme.colorScheme.onBackground)
            Text(
                stringResource(if (signingIn != null) Res.string.google_login_waiting else Res.string.google_login_text),
                style = typo().bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (signingIn != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp))
                    TextButton(onClick = { signingIn?.cancel() }) {
                        Text(stringResource(Res.string.cancel), color = LocalContentColor.current)
                    }
                }
            } else {
                Button(onClick = ::signIn) {
                    Text(stringResource(Res.string.google_login_button), style = typo().labelMedium, color = LocalContentColor.current)
                }
                problem?.let {
                    Text(stringResource(it), style = typo().bodyMedium, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                }
                if (paired) {
                    Text(
                        stringResource(Res.string.sign_in_needed_paired),
                        style = typo().bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    TextButton(onClick = { withPhone = true }) {
                        Text(stringResource(Res.string.sign_in_needed_phone), color = LocalContentColor.current)
                    }
                }
            }
        }
    }
    if (withPhone) LoginSyncDialog(onDismiss = { withPhone = false })
}
