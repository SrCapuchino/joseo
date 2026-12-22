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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maxrave.domain.manager.DataStoreManager
import com.maxrave.simpmusic.expect.ui.isLyricsBlurSupported
import com.maxrave.simpmusic.ui.component.AppleMusicLyricPaddingX
import com.maxrave.simpmusic.ui.component.LyricsOffsetFloatingControl
import com.maxrave.simpmusic.ui.component.LyricsView
import com.maxrave.simpmusic.ui.component.hasTiming
import com.maxrave.simpmusic.ui.component.lyrics.ShareLyricsSheet
import com.maxrave.simpmusic.ui.component.lyrics.toShareLyricsLines
import com.maxrave.simpmusic.ui.icon.AvTimer
import com.maxrave.simpmusic.ui.icon.OpenInFull
import com.maxrave.simpmusic.ui.icon.Share
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.icon.ThumbsUpDown
import com.maxrave.simpmusic.ui.screen.player.content.NowPlayingContentActions
import com.maxrave.simpmusic.ui.screen.player.content.NowPlayingContentState
import com.maxrave.simpmusic.ui.screen.player.content.applemusic.appleMusicVerticalFadeEdges
import com.maxrave.simpmusic.ui.screen.player.content.canVote
import com.maxrave.simpmusic.ui.theme.typo
import com.maxrave.simpmusic.viewModel.UIEvent
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.lyrics_offset
import simpmusic.composeapp.generated.resources.player_lyrics_find
import simpmusic.composeapp.generated.resources.player_lyrics_fullscreen
import simpmusic.composeapp.generated.resources.player_lyrics_none
import simpmusic.composeapp.generated.resources.player_lyrics_searching
import simpmusic.composeapp.generated.resources.player_lyrics_share
import simpmusic.composeapp.generated.resources.player_lyrics_vote

private const val SEARCH_LIMIT_MS = 40_000L

/**
 * The lyrics page: the app's own [LyricsView], with its tools in a row of their own above it — share
 * as a picture, timing, full screen — so they never cover a line and never hide.
 */
@Composable
internal fun JoseoLyricsPanel(
    state: NowPlayingContentState,
    actions: NowPlayingContentActions,
    modifier: Modifier = Modifier,
    dataStoreManager: DataStoreManager = koinInject(),
) {
    val lyricsData = state.screenData.lyricsData
    if (lyricsData == null) {
        // A source that never answers must not leave the wheel turning for ever.
        var gaveUp by remember(state.videoId) { mutableStateOf(false) }
        LaunchedEffect(state.videoId) {
            delay(SEARCH_LIMIT_MS)
            gaveUp = true
        }
        JoseoNoLyrics(searching = !state.screenData.lyricsNotFound && !gaveUp, onFind = actions.onShowMoreSheet, modifier = modifier)
        return
    }
    var showShareSheet by rememberSaveable { mutableStateOf(false) }
    // The Apple Music lyrics style insets its own lines; the classic one leaves the gutter to us.
    val lyricsStyle by dataStoreManager.lyricsStyle.collectAsStateWithLifecycle(DataStoreManager.LYRICS_STYLE_CLASSIC)
    val rendererOwnsGutter = lyricsStyle == DataStoreManager.LYRICS_STYLE_APPLE_MUSIC && isLyricsBlurSupported()

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (lyricsData.hasTiming()) {
                LyricsOffsetFloatingControl(
                    offsetMs = state.lyricsOffsetMs.toInt(),
                    onOffsetChange = actions.onLyricsOffsetChange,
                    backdrop = null,
                ) { onClick -> JoseoToolButton(SimpIcons.AvTimer, stringResource(Res.string.lyrics_offset), onClick = onClick) }
            }
            if (lyricsData.canVote()) {
                JoseoToolButton(SimpIcons.ThumbsUpDown, stringResource(Res.string.player_lyrics_vote), onClick = actions.onShowVoteDialog)
            }
            JoseoToolButton(SimpIcons.Share, stringResource(Res.string.player_lyrics_share)) { showShareSheet = true }
            JoseoToolButton(SimpIcons.OpenInFull, stringResource(Res.string.player_lyrics_fullscreen), onClick = actions.onShowFullscreenLyrics)
        }
        LyricsView(
            lyricsData = lyricsData,
            timeLine = state.timelineFlow,
            onLineClick = { actions.onUIEvent(UIEvent.UpdateProgress(it)) },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .appleMusicVerticalFadeEdges(topFade = 24.dp, bottomFade = 32.dp)
                    .padding(horizontal = if (rendererOwnsGutter) 0.dp else AppleMusicLyricPaddingX),
            backgroundColor = Color.Transparent,
        )
    }

    if (showShareSheet) {
        ShareLyricsSheet(
            lines = lyricsData.toShareLyricsLines(),
            songTitle = state.screenData.nowPlayingTitle,
            artistName = state.screenData.artistName,
            artwork = state.screenData.bitmap,
            seedColor = state.startColor.value,
            initialLineIndex = state.currentLyricLineIndex,
            onDismiss = { showShareSheet = false },
        )
    }
}

/** Says what is going on instead of leaving an empty page, and offers the way out. */
@Composable
private fun JoseoNoLyrics(
    searching: Boolean,
    onFind: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (searching) {
            CircularProgressIndicator(color = Color.White, trackColor = Color.Transparent)
            Spacer(Modifier.height(16.dp))
        }
        Text(
            text = stringResource(if (searching) Res.string.player_lyrics_searching else Res.string.player_lyrics_none),
            style = typo().titleMedium.copy(color = Color.White),
            textAlign = TextAlign.Center,
        )
        if (!searching) {
            Spacer(Modifier.height(18.dp))
            Box(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(JoseoGlassFill)
                        .clickable(role = Role.Button, onClick = onFind)
                        .padding(horizontal = 22.dp, vertical = 13.dp),
            ) {
                Text(text = stringResource(Res.string.player_lyrics_find), style = typo().labelMedium.copy(color = Color.White))
            }
        }
    }
}
