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
package com.maxrave.simpmusic.queue

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.maxrave.domain.data.entities.DownloadState
import com.maxrave.domain.manager.DataStoreManager
import com.maxrave.domain.mediaservice.handler.MediaPlayerHandler
import com.maxrave.domain.repository.SongRepository
import com.maxrave.domain.repository.StreamRepository
import com.maxrave.logger.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.milliseconds

// Added for Joseo.

/** How long a song has to stay on the page before it is worth asking for. */
private val SETTLE = 600.milliseconds

/**
 * Finds a song's link before it is tapped, so it starts at once. One song at a time and never a whole
 * list: YouTube turns away a connection that asks for many in a row.
 */
class SongPreparer(
    private val streamRepository: StreamRepository,
    private val songRepository: SongRepository,
    private val dataStoreManager: DataStoreManager,
    private val handler: MediaPlayerHandler,
) {
    private val oneAtATime = Mutex()

    suspend fun prepare(videoId: String) {
        delay(SETTLE)
        if (handler.nowPlaying.value?.mediaId == videoId) return
        try {
            withContext(Dispatchers.IO) {
                oneAtATime.withLock {
                    val stored = songRepository.getSongById(videoId).firstOrNull()
                    if (stored?.downloadState != DownloadState.STATE_DOWNLOADED) {
                        streamRepository.prepare(dataStoreManager, videoId)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The tap finds it out for itself and says so.
            Logger.w("SongPreparer", "$videoId: ${e.message}")
        }
    }
}

/** Prepares [videoId] while this is on screen. Null while the page is still loading. */
@Composable
fun PrepareSong(videoId: String?) {
    val preparer: SongPreparer = koinInject()
    LaunchedEffect(videoId) { if (!videoId.isNullOrEmpty()) preparer.prepare(videoId) }
}
