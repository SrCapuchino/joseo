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

package com.maxrave.simpmusic.librarycopy

import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maxrave.domain.repository.LibraryCopyInfo
import com.maxrave.domain.repository.LibraryCopyRepository
import com.maxrave.simpmusic.ui.component.SettingItem
import com.maxrave.simpmusic.ui.theme.typo
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import multiplatform.network.cmptoast.ToastDuration
import multiplatform.network.cmptoast.ToastGravity
import multiplatform.network.cmptoast.showToast
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.library_copy_anew
import simpmusic.composeapp.generated.resources.library_copy_empty
import simpmusic.composeapp.generated.resources.library_copy_found
import simpmusic.composeapp.generated.resources.library_copy_found_text
import simpmusic.composeapp.generated.resources.library_copy_get
import simpmusic.composeapp.generated.resources.library_copy_getting
import simpmusic.composeapp.generated.resources.library_copy_none
import simpmusic.composeapp.generated.resources.library_copy_not_restored
import simpmusic.composeapp.generated.resources.library_copy_ready
import simpmusic.composeapp.generated.resources.library_copy_restored
import simpmusic.composeapp.generated.resources.library_copy_saved
import simpmusic.composeapp.generated.resources.library_copy_setting
import kotlin.time.Instant

/** On a new phone, offers the library the old one left in the user's Google account. */
@Composable
fun LibraryCopyHost(
    copies: LibraryCopyRepository,
    blocked: Boolean,
) {
    var found by remember { mutableStateOf<LibraryCopyInfo?>(null) }
    var later by rememberSaveable { mutableStateOf(false) }
    var restoring by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(copies) { found = copies.waiting() }
    val copy = found ?: return
    if (blocked || later) return
    LibraryCopyDialog(
        copy = copy,
        restoring = restoring,
        onRestore = {
            restoring = true
            scope.launch {
                val done = copies.restore()
                restoring = false
                // Kept when it failed: it is offered again the next time.
                if (done) found = null else later = true
                showToast(
                    message = getString(if (done) Res.string.library_copy_restored else Res.string.library_copy_not_restored),
                    duration = ToastDuration.Long,
                    gravity = ToastGravity.Bottom,
                )
            }
        },
        onDiscard = {
            scope.launch {
                copies.discard()
                found = null
            }
        },
        onLater = { later = true },
    )
}

@Composable
internal fun LibraryCopyDialog(
    copy: LibraryCopyInfo,
    restoring: Boolean,
    onRestore: () -> Unit,
    onDiscard: () -> Unit,
    onLater: () -> Unit,
) {
    AlertDialog(
        // Outside or Back only puts it off: starting anew has to be said on purpose.
        onDismissRequest = { if (!restoring) onLater() },
        title = { Text(stringResource(Res.string.library_copy_found), style = typo().titleMedium) },
        text = {
            Text(
                text =
                    if (restoring) {
                        stringResource(Res.string.library_copy_getting)
                    } else {
                        stringResource(Res.string.library_copy_found_text, savedOn(copy.savedAt), copy.playlists, copy.likes, copy.artists)
                    },
                style = typo().bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            if (!restoring) TextButton(onClick = onRestore) { Text(stringResource(Res.string.library_copy_get), color = LocalContentColor.current) }
        },
        dismissButton = {
            if (!restoring) TextButton(onClick = onDiscard) { Text(stringResource(Res.string.library_copy_anew), color = LocalContentColor.current) }
        },
    )
}

/** "23/12/2026, 9:05": day first, as our two languages here read it. */
private fun savedOn(epochMillis: Long): String =
    Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault()).run {
        "$day/${month.number}/$year, $hour:${minute.toString().padStart(2, '0')}"
    }

/** The row in Settings: when the copy was last made, and a tap to make it now. */
@Composable
fun LibraryCopySetting(copies: LibraryCopyRepository = koinInject()) {
    val savedAt by copies.savedAt.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    SettingItem(
        title = stringResource(Res.string.library_copy_setting),
        subtitle = savedAt?.let { stringResource(Res.string.library_copy_ready, savedOn(it)) } ?: stringResource(Res.string.library_copy_none),
        onClick = {
            scope.launch {
                val saved = copies.save(now = true)
                showToast(
                    message = getString(if (saved) Res.string.library_copy_saved else Res.string.library_copy_empty),
                    duration = ToastDuration.Long,
                    gravity = ToastGravity.Bottom,
                )
            }
        },
    )
}
