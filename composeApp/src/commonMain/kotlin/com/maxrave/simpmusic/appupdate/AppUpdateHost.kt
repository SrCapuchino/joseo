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
package com.maxrave.simpmusic.appupdate

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maxrave.simpmusic.ui.component.SettingItem
import com.maxrave.simpmusic.ui.theme.typo
import org.jetbrains.compose.resources.stringResource
import org.koin.mp.KoinPlatform
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.app_update_auto
import simpmusic.composeapp.generated.resources.app_update_check
import simpmusic.composeapp.generated.resources.app_update_checking
import simpmusic.composeapp.generated.resources.app_update_download
import simpmusic.composeapp.generated.resources.app_update_downloading
import simpmusic.composeapp.generated.resources.app_update_failed
import simpmusic.composeapp.generated.resources.app_update_install
import simpmusic.composeapp.generated.resources.app_update_installing
import simpmusic.composeapp.generated.resources.app_update_later
import simpmusic.composeapp.generated.resources.app_update_no_answer
import simpmusic.composeapp.generated.resources.app_update_none
import simpmusic.composeapp.generated.resources.app_update_ready
import simpmusic.composeapp.generated.resources.app_update_size
import simpmusic.composeapp.generated.resources.app_update_title
import simpmusic.composeapp.generated.resources.retry

/** Checks once per launch and shows what there is to decide. Waits while [blocked] by another dialog. */
@Composable
fun AppUpdateHost(
    updater: AppUpdater,
    blocked: Boolean,
) {
    val step by updater.step.collectAsStateWithLifecycle()
    LaunchedEffect(updater) { updater.check(byHand = false) }
    if (blocked) return
    // A check that failed is told by the row in Settings that asked for it.
    val release =
        when (val now = step) {
            is UpdateStep.Available -> now.release
            is UpdateStep.Downloading -> now.release
            is UpdateStep.Ready -> now.release
            is UpdateStep.Installing -> now.release
            is UpdateStep.Failed -> now.release ?: return
            else -> return
        }
    AlertDialog(
        onDismissRequest = { if (step !is UpdateStep.Installing) updater.dismiss() },
        title = { Text(stringResource(Res.string.app_update_title), style = typo().titleMedium) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                Text(
                    text =
                        when (step) {
                            is UpdateStep.Available -> stringResource(Res.string.app_update_size, megabytes(release.size))
                            is UpdateStep.Downloading -> stringResource(Res.string.app_update_downloading)
                            is UpdateStep.Installing -> stringResource(Res.string.app_update_installing)
                            is UpdateStep.Failed -> stringResource(Res.string.app_update_failed)
                            else -> stringResource(Res.string.app_update_ready)
                        },
                    style = typo().bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                (step as? UpdateStep.Downloading)?.let { now ->
                    LinearProgressIndicator(progress = { now.fraction }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp))
                }
                if (release.notes.isNotEmpty()) {
                    Text(
                        text = release.notes,
                        style = typo().bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }
        },
        confirmButton = {
            val (label, action) =
                when (step) {
                    is UpdateStep.Available -> Res.string.app_update_download to { updater.download(release) }
                    is UpdateStep.Ready -> Res.string.app_update_install to { updater.install(release) }
                    is UpdateStep.Failed -> Res.string.retry to { updater.download(release) }
                    else -> return@AlertDialog
                }
            TextButton(onClick = action) { Text(stringResource(label), color = LocalContentColor.current) }
        },
        dismissButton = {
            if (step !is UpdateStep.Installing) {
                TextButton(onClick = updater::dismiss) { Text(stringResource(Res.string.app_update_later), color = LocalContentColor.current) }
            }
        },
    )
}

/** The row in Settings. */
@Composable
fun AppUpdateSetting() {
    val updater = remember { KoinPlatform.getKoin().getOrNull<AppUpdater>() } ?: return
    val step by updater.step.collectAsStateWithLifecycle()
    SettingItem(
        title = stringResource(Res.string.app_update_check),
        subtitle =
            stringResource(
                when (val now = step) {
                    is UpdateStep.Checking -> Res.string.app_update_checking
                    is UpdateStep.UpToDate -> Res.string.app_update_none
                    is UpdateStep.Failed -> if (now.release == null) Res.string.app_update_no_answer else Res.string.app_update_failed
                    else -> Res.string.app_update_auto
                },
            ),
        onClick = { updater.check(byHand = true) },
    )
}

private fun megabytes(bytes: Long): Int = ((bytes + 500_000) / 1_000_000).toInt()
