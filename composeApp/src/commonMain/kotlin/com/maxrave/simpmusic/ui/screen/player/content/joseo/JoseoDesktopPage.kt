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

package com.maxrave.simpmusic.ui.screen.player.content.joseo

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.maxrave.simpmusic.escritorio.DesktopPlayerPage
import com.maxrave.simpmusic.escritorio.DesktopPlayerTab
import com.maxrave.simpmusic.sala.SalaState
import com.maxrave.simpmusic.ui.screen.player.content.AppleMusicArtworkBackdrop
import com.maxrave.simpmusic.ui.screen.player.content.NowPlayingContentActions
import com.maxrave.simpmusic.ui.screen.player.content.NowPlayingContentState
import com.maxrave.simpmusic.ui.screen.player.content.applemusic.rememberAppleMusicTypography
import com.maxrave.simpmusic.ui.theme.typo
import com.maxrave.simpmusic.viewModel.UIEvent
import org.jetbrains.compose.resources.stringResource
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.lyrics
import simpmusic.composeapp.generated.resources.player_pause
import simpmusic.composeapp.generated.resources.player_play
import simpmusic.composeapp.generated.resources.queue

/** The computer's big player: the cover on one side, the lyrics or the queue on the other. The bar under it plays. */
@Composable
internal fun JoseoDesktopPage(
    state: NowPlayingContentState,
    actions: NowPlayingContentActions,
    onStartMix: () -> Unit,
    mixing: Boolean,
    room: SalaState,
) {
    val typography = rememberAppleMusicTypography()
    val coverColor = joseoCoverColor(state)
    val colors = rememberJoseoColors(coverColor)
    // The cover never shrinks here: there is room for everything at once.
    val still = remember { mutableFloatStateOf(0f) }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AppleMusicArtworkBackdrop(state = state, actions = actions, seedColor = coverColor, animate = true)
        Column(Modifier.fillMaxSize()) {
            JoseoTopBar(state, actions, Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            Row(Modifier.weight(1f).fillMaxWidth().padding(start = 48.dp, end = 40.dp, bottom = 24.dp)) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    val coverSize = minOf(maxWidth, maxHeight - 104.dp, 560.dp).coerceAtLeast(120.dp)
                    Column(Modifier.width(coverSize)) {
                        JoseoCoverPager(
                            state = state,
                            actions = actions,
                            coverSize = coverSize,
                            smallScale = 1f,
                            shrink = still,
                            atRest = true,
                            onTap = { actions.onUIEvent(UIEvent.PlayPause) },
                            tapLabel = stringResource(if (state.controllerState.isPlaying) Res.string.player_pause else Res.string.player_play),
                            modifier = Modifier.fillMaxWidth().height(coverSize),
                            breathes = false,
                        )
                        JoseoTitleBlock(state, actions, Modifier.padding(top = 20.dp))
                    }
                }
                Spacer(Modifier.width(56.dp))
                Column(Modifier.weight(1.15f).fillMaxHeight()) {
                    Tabs(colors)
                    Crossfade(DesktopPlayerPage.tab, Modifier.weight(1f).fillMaxWidth(), tween(180), label = "joseoDesktopPanel") { tab ->
                        when (tab) {
                            DesktopPlayerTab.LYRICS -> JoseoLyricsPanel(state, actions, fullscreenButton = false)
                            DesktopPlayerTab.QUEUE -> JoseoQueuePanel(state, actions, typography, colors, room) { MixButton(mixing, onStartMix) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Tabs(colors: JoseoPlayerColors) {
    Row(Modifier.padding(start = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(DesktopPlayerTab.LYRICS to Res.string.lyrics, DesktopPlayerTab.QUEUE to Res.string.queue).forEach { (tab, name) ->
            val on = DesktopPlayerPage.tab == tab
            val fill by animateColorAsState(if (on) colors.accent else Color.White.copy(alpha = 0.1f), label = "joseoDesktopTab")
            Text(
                text = stringResource(name),
                style = typo().labelMedium.copy(color = if (on) colors.onAccent else Color.White),
                modifier =
                    Modifier
                        .clip(CircleShape)
                        .background(fill)
                        .selectable(selected = on, role = Role.Tab) { DesktopPlayerPage.tab = tab }
                        .padding(horizontal = 18.dp, vertical = 9.dp),
            )
        }
    }
}
