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

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.maxrave.domain.data.entities.SongEntity
import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.domain.mediaservice.handler.MediaPlayerHandler
import com.maxrave.domain.repository.SongRepository
import com.maxrave.domain.utils.toSongEntity
import com.maxrave.domain.utils.toTrack
import com.maxrave.simpmusic.sala.Sala
import com.maxrave.simpmusic.ui.icon.Favorite
import com.maxrave.simpmusic.ui.icon.FavoriteBorder
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.icon.SkipNext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.lastOrNull
import kotlinx.coroutines.launch
import multiplatform.network.cmptoast.ToastDuration
import multiplatform.network.cmptoast.ToastGravity
import multiplatform.network.cmptoast.showToast
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.like
import simpmusic.composeapp.generated.resources.swipe_liked
import simpmusic.composeapp.generated.resources.swipe_next
import simpmusic.composeapp.generated.resources.swipe_next_done
import simpmusic.composeapp.generated.resources.swipe_unlike
import simpmusic.composeapp.generated.resources.swipe_unliked
import kotlin.math.abs
import kotlin.math.roundToInt

// Added for Joseo.

/** What a swipe on a song does, wherever the row is. */
class SongSwipeActions(
    private val songRepository: SongRepository,
    private val handler: MediaPlayerHandler,
    private val sala: Sala,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun playNext(track: Track) {
        if (sala.active) return sala.add(listOf(track))
        scope.launch {
            // Next to nothing there is no "next": the song starts the queue.
            if (handler.queueData.value?.data?.listTracks.isNullOrEmpty()) {
                handler.loadMoreCatalog(arrayListOf(track))
            } else {
                handler.playNext(track)
            }
            say(Res.string.swipe_next_done)
        }
    }

    fun setLiked(
        song: SongEntity,
        liked: Boolean,
    ) {
        scope.launch {
            songRepository.insertSong(song).lastOrNull()
            songRepository.updateLikeStatus(song.videoId, if (liked) 1 else 0)
            say(if (liked) Res.string.swipe_liked else Res.string.swipe_unliked)
        }
    }

    private suspend fun say(text: StringResource) =
        showToast(message = getString(text), duration = ToastDuration.Short, gravity = ToastGravity.Bottom)
}

private val ARM_AT = 72.dp
private val LIKE_COLOR = Color(0xFFE5486D)

@Stable
class SongSwipeState internal constructor(
    private val scope: CoroutineScope,
    private val armAt: Float,
) {
    var offset by mutableFloatStateOf(0f)
        private set

    /** Letting go now does it. */
    val armed by derivedStateOf { abs(offset) >= armAt }
    val toNext by derivedStateOf { offset > 0f }
    val moving by derivedStateOf { offset != 0f }
    val progress get() = (abs(offset) / armAt).coerceAtMost(1f)

    internal var enabled by mutableStateOf(false)
    internal var liked by mutableStateOf(false)
    internal var onArmed: () -> Unit = {}
    internal var onNext: () -> Unit = {}
    internal var onLike: () -> Unit = {}
    private var settling: Job? = null

    internal fun drag(amount: Float) {
        settling?.cancel()
        val wasArmed = armed
        // Past the point where it is decided the row gets heavy, so it says "enough".
        offset += if (armed && amount * offset > 0f) amount * 0.3f else amount
        if (armed && !wasArmed) onArmed()
    }

    internal fun release(act: Boolean) {
        if (act && armed) if (toNext) onNext() else onLike()
        settling =
            scope.launch {
                animate(offset, 0f, animationSpec = spring(stiffness = Spring.StiffnessMedium)) { value, _ -> offset = value }
            }
    }
}

/** A song row's swipe: to the right plays it next, to the left likes it. Off where [enabled] is false. */
@Composable
fun rememberSongSwipe(
    track: Track?,
    songEntity: SongEntity?,
    liked: Boolean,
    enabled: Boolean,
): SongSwipeState {
    val actions: SongSwipeActions = koinInject()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val armAt = with(LocalDensity.current) { ARM_AT.toPx() }
    val state = remember(armAt) { SongSwipeState(scope, armAt) }
    state.enabled = enabled
    state.liked = liked
    state.onArmed = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
    state.onNext = { (track ?: songEntity?.toTrack())?.let(actions::playNext) }
    state.onLike = { (songEntity ?: track?.toSongEntity())?.let { actions.setLiked(it, !liked) } }
    return state
}

/** The row itself: follows the finger. */
fun Modifier.songSwipe(state: SongSwipeState): Modifier =
    offset { IntOffset(state.offset.roundToInt(), 0) }
        .then(
            if (!state.enabled) {
                Modifier
            } else {
                Modifier.pointerInput(state) {
                    detectHorizontalDragGestures(
                        onDragEnd = { state.release(act = true) },
                        onDragCancel = { state.release(act = false) },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            state.drag(amount)
                        },
                    )
                }
            },
        )

/** What shows in the gap the row leaves: the colour, the icon and the name of what is about to happen. */
@Composable
fun BoxScope.SongSwipeBackground(
    state: SongSwipeState,
    contentColor: Color,
) {
    if (!state.moving) return
    val next = state.toNext
    val color = if (next) MaterialTheme.colorScheme.primary else LIKE_COLOR
    Row(
        modifier =
            Modifier
                .matchParentSize()
                .drawBehind {
                    val gap = abs(state.offset).coerceAtMost(size.width)
                    drawRect(
                        color = color.copy(alpha = if (state.armed) 0.5f else 0.22f * state.progress),
                        topLeft = Offset(if (next) 0f else size.width - gap, 0f),
                        size = Size(gap, size.height),
                    )
                }.padding(horizontal = 20.dp),
        horizontalArrangement = if (next) Arrangement.Start else Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector =
                when {
                    next -> SimpIcons.SkipNext
                    state.liked -> SimpIcons.FavoriteBorder
                    else -> SimpIcons.Favorite
                },
            contentDescription =
                stringResource(
                    when {
                        next -> Res.string.swipe_next
                        state.liked -> Res.string.swipe_unlike
                        else -> Res.string.like
                    },
                ),
            tint = contentColor,
            modifier =
                Modifier
                    .size(26.dp)
                    .graphicsLayer {
                        alpha = state.progress
                        val scale = if (state.armed) 1.15f else 0.7f + 0.3f * state.progress
                        scaleX = scale
                        scaleY = scale
                    },
        )
    }
}
