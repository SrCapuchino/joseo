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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maxrave.domain.mediaservice.handler.MediaPlayerHandler
import com.maxrave.domain.repository.DeviceCommand
import com.maxrave.domain.repository.OtherDevice
import com.maxrave.simpmusic.extension.LeftToRight
import com.maxrave.simpmusic.ui.component.SurfaceDarkColors
import com.maxrave.simpmusic.ui.component.joseo.SHELF_EDGE
import com.maxrave.simpmusic.ui.component.joseo.ShelfCover
import com.maxrave.simpmusic.ui.component.joseo.glassCard
import com.maxrave.simpmusic.ui.component.rememberHolderPainter
import com.maxrave.simpmusic.ui.icon.Close
import com.maxrave.simpmusic.ui.icon.Computer
import com.maxrave.simpmusic.ui.icon.Pause
import com.maxrave.simpmusic.ui.icon.PlayArrow
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.icon.SkipNext
import com.maxrave.simpmusic.ui.icon.SkipPrevious
import com.maxrave.simpmusic.ui.icon.Smartphone
import com.maxrave.simpmusic.ui.theme.ArtworkShape
import com.maxrave.simpmusic.ui.theme.typo
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.devices_closed
import simpmusic.composeapp.generated.resources.devices_dismiss
import simpmusic.composeapp.generated.resources.devices_here
import simpmusic.composeapp.generated.resources.devices_looking
import simpmusic.composeapp.generated.resources.devices_offer_paused
import simpmusic.composeapp.generated.resources.devices_offer_playing
import simpmusic.composeapp.generated.resources.devices_open
import simpmusic.composeapp.generated.resources.devices_pair_hint
import simpmusic.composeapp.generated.resources.devices_paused
import simpmusic.composeapp.generated.resources.devices_playing
import simpmusic.composeapp.generated.resources.devices_there
import simpmusic.composeapp.generated.resources.devices_title
import simpmusic.composeapp.generated.resources.player_next
import simpmusic.composeapp.generated.resources.player_pause
import simpmusic.composeapp.generated.resources.player_play
import simpmusic.composeapp.generated.resources.player_previous

/** Starts listening to the other devices, and tells when this one leaves the screen. */
@Composable
fun DevicesOnScreen(aparatos: Aparatos = koinInject()) {
    LifecycleStartEffect(Unit) {
        aparatos.start()
        aparatos.onScreen(true)
        onStopOrDispose { aparatos.onScreen(false) }
    }
}

private fun OtherDevice.icon(): ImageVector = if (isComputer) SimpIcons.Computer else SimpIcons.Smartphone

private fun OtherDevice.songLine(): String = song?.let { listOf(it.title, it.artist).filter(String::isNotBlank).joinToString(" · ") }.orEmpty()

// ===== On Home =====

/** What another device plays, or was the last one to play, ready to go on here. Nothing otherwise. */
@Composable
fun DeviceOffer(aparatos: Aparatos = koinInject()) {
    val offer by aparatos.offer.collectAsStateWithLifecycle()
    val busy by aparatos.busy.collectAsStateWithLifecycle()
    // Kept while the card folds away, when there is nothing to offer any more.
    val shown = remember { mutableStateOf(offer) }.also { if (offer != null) it.value = offer }.value
    AnimatedVisibility(visible = offer != null) {
        if (shown != null) {
            DeviceOfferCard(
                device = shown,
                busy = busy == shown.id,
                onHere = { aparatos.bringHere(shown) },
                onCommand = { aparatos.command(shown, it) },
                onDismiss = aparatos::dismissOffer,
            )
        }
    }
}

@Composable
internal fun DeviceOfferCard(
    device: OtherDevice,
    busy: Boolean,
    onHere: () -> Unit,
    onCommand: (DeviceCommand) -> Unit,
    onDismiss: () -> Unit,
) {
    val song = device.song ?: return
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .padding(horizontal = SHELF_EDGE, vertical = 6.dp)
            .widthIn(max = 720.dp)
            .fillMaxWidth()
            .glassCard(RoundedCornerShape(16.dp))
            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ShelfCover(song.cover, rememberHolderPainter(), Modifier.size(48.dp).clip(ArtworkShape))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(device.icon(), contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(if (song.playing) Res.string.devices_offer_playing else Res.string.devices_offer_paused, device.name),
                        style = typo().bodySmall,
                        color = colors.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = song.title,
                    style = typo().labelMedium,
                    color = colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (song.artist.isNotBlank()) {
                    Text(
                        text = song.artist,
                        style = typo().bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(SimpIcons.Close, stringResource(Res.string.devices_dismiss), tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(top = 6.dp, end = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            if (song.playing) RemoteControls(true, !busy, colors.onBackground, onCommand) else Spacer(Modifier.width(1.dp))
            DeviceButton(stringResource(Res.string.devices_here), busy, colors.primary, colors.onPrimary, onHere)
        }
    }
}

// ===== In the sheet of outputs =====

/** The listener's own devices among the places the music can go to. */
@Composable
internal fun DevicesInOutputSheet(
    colors: SurfaceDarkColors,
    onMoved: () -> Unit,
    aparatos: Aparatos = koinInject(),
    handler: MediaPlayerHandler = koinInject(),
) {
    val devices by aparatos.devices.collectAsStateWithLifecycle()
    val busy by aparatos.busy.collectAsStateWithLifecycle()
    val looking by aparatos.looking.collectAsStateWithLifecycle()
    val here by handler.nowPlaying.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { aparatos.look() }
    DeviceRows(
        devices = devices,
        songHere = here?.mediaId?.isNotBlank() == true,
        busy = busy,
        looking = looking,
        colors = colors,
        onHere = {
            aparatos.bringHere(it)
            onMoved()
        },
        onThere = {
            aparatos.sendThere(it)
            onMoved()
        },
        onCommand = aparatos::command,
    )
}

@Composable
internal fun DeviceRows(
    devices: List<OtherDevice>,
    songHere: Boolean,
    busy: String?,
    looking: Boolean,
    colors: SurfaceDarkColors,
    onHere: (OtherDevice) -> Unit,
    onThere: (OtherDevice) -> Unit,
    onCommand: (OtherDevice, DeviceCommand) -> Unit,
) {
    HorizontalDivider(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), thickness = 1.dp, color = colors.content.copy(alpha = 0.10f))
    Text(
        text = stringResource(Res.string.devices_title),
        style = typo().bodySmall,
        color = colors.subtitle,
        modifier = Modifier.fillMaxWidth().padding(start = 32.dp, end = 20.dp, top = 4.dp, bottom = 2.dp),
    )
    if (devices.isEmpty()) {
        Text(
            text = stringResource(Res.string.devices_pair_hint),
            style = typo().bodySmall,
            color = colors.subtitle,
            modifier = Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 2.dp, bottom = 8.dp),
        )
    }
    devices.forEach { device ->
        val song = device.song
        // What sounds is what one wants to move, so sending it the other way round is not offered then.
        val there = songHere && device.open && song?.playing != true
        val move: @Composable () -> Unit = {
            DeviceButton(
                text = stringResource(if (there) Res.string.devices_there else Res.string.devices_here),
                busy = busy == device.id,
                container = colors.content,
                content = colors.container,
            ) { if (there) onThere(device) else onHere(device) }
        }
        val withControls = song != null && device.open
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Icon(device.icon(), contentDescription = null, tint = colors.content, modifier = Modifier.size(24.dp))
                }
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(device.name, style = typo().labelSmall, color = colors.content, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text =
                            when {
                                song?.playing == true -> stringResource(Res.string.devices_playing, device.songLine())
                                !device.open && looking -> stringResource(Res.string.devices_looking)
                                !device.open -> stringResource(Res.string.devices_closed)
                                song != null -> stringResource(Res.string.devices_paused, device.songLine())
                                else -> stringResource(Res.string.devices_open)
                            },
                        style = typo().bodySmall,
                        color = colors.subtitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!withControls && (there || song != null)) {
                    Spacer(Modifier.width(8.dp))
                    move()
                }
            }
            if (withControls) {
                FlowRow(
                    Modifier.fillMaxWidth().padding(start = 46.dp, top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    RemoteControls(song?.playing == true, busy == null, colors.content) { onCommand(device, it) }
                    move()
                }
            }
        }
    }
}

@Composable
private fun RemoteControls(
    playing: Boolean,
    enabled: Boolean,
    tint: Color,
    onCommand: (DeviceCommand) -> Unit,
) = LeftToRight {
    Row(verticalAlignment = Alignment.CenterVertically) {
        @Composable
        fun control(
            icon: ImageVector,
            name: String,
            command: DeviceCommand,
        ) = IconButton(onClick = { onCommand(command) }, enabled = enabled) {
            Icon(icon, contentDescription = name, tint = tint.copy(alpha = if (enabled) 1f else 0.4f), modifier = Modifier.size(26.dp))
        }
        control(SimpIcons.SkipPrevious, stringResource(Res.string.player_previous), DeviceCommand.PREVIOUS)
        control(
            if (playing) SimpIcons.Pause else SimpIcons.PlayArrow,
            stringResource(if (playing) Res.string.player_pause else Res.string.player_play),
            if (playing) DeviceCommand.PAUSE else DeviceCommand.PLAY,
        )
        control(SimpIcons.SkipNext, stringResource(Res.string.player_next), DeviceCommand.NEXT)
    }
}

@Composable
private fun DeviceButton(
    text: String,
    busy: Boolean,
    container: Color,
    content: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .height(40.dp)
                .defaultMinSize(minWidth = 96.dp)
                .clip(CircleShape)
                .background(container)
                .clickable(enabled = !busy, role = Role.Button, onClick = onClick)
                .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(18.dp), color = content, strokeWidth = 2.dp)
        } else {
            Text(text, style = typo().labelSmall, color = content, maxLines = 1)
        }
    }
}
