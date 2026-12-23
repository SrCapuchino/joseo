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

package com.maxrave.simpmusic.playlistimport

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.eygraber.uri.toKmpUri
import com.maxrave.domain.data.model.importdata.ImportSong
import com.maxrave.domain.repository.AccountLikes
import com.maxrave.logger.Logger
import com.maxrave.simpmusic.expect.ui.filePickerResult
import com.maxrave.simpmusic.ui.component.EndOfModalBottomSheet
import com.maxrave.simpmusic.ui.component.SheetHandle
import com.maxrave.simpmusic.ui.component.SheetSurface
import com.maxrave.simpmusic.ui.component.rememberHolderPainter
import com.maxrave.simpmusic.ui.icon.CheckCircle
import com.maxrave.simpmusic.ui.icon.Error
import com.maxrave.simpmusic.ui.icon.Favorite
import com.maxrave.simpmusic.ui.icon.Search
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.theme.ArtworkShape
import com.maxrave.simpmusic.ui.theme.typo
import com.maxrave.simpmusic.viewModel.readPickedFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import multiplatform.network.cmptoast.ToastDuration
import multiplatform.network.cmptoast.ToastGravity
import multiplatform.network.cmptoast.showToast
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.cancel
import simpmusic.composeapp.generated.resources.import_again
import simpmusic.composeapp.generated.resources.import_complete
import simpmusic.composeapp.generated.resources.import_added
import simpmusic.composeapp.generated.resources.import_background
import simpmusic.composeapp.generated.resources.import_done
import simpmusic.composeapp.generated.resources.import_done_named
import simpmusic.composeapp.generated.resources.import_doubtful
import simpmusic.composeapp.generated.resources.import_field
import simpmusic.composeapp.generated.resources.import_file
import simpmusic.composeapp.generated.resources.import_go
import simpmusic.composeapp.generated.resources.import_help
import simpmusic.composeapp.generated.resources.import_missing
import simpmusic.composeapp.generated.resources.import_next
import simpmusic.composeapp.generated.resources.import_no_connection
import simpmusic.composeapp.generated.resources.import_not_a_list
import simpmusic.composeapp.generated.resources.import_not_public
import simpmusic.composeapp.generated.resources.import_partial
import simpmusic.composeapp.generated.resources.import_playlist
import simpmusic.composeapp.generated.resources.import_reading
import simpmusic.composeapp.generated.resources.import_searching
import simpmusic.composeapp.generated.resources.import_see_playlists
import simpmusic.composeapp.generated.resources.import_shared
import simpmusic.composeapp.generated.resources.import_songs
import simpmusic.composeapp.generated.resources.import_to
import simpmusic.composeapp.generated.resources.import_to_likes
import simpmusic.composeapp.generated.resources.import_to_playlist
import simpmusic.composeapp.generated.resources.import_unnamed
import simpmusic.composeapp.generated.resources.import_unsearched
import simpmusic.composeapp.generated.resources.import_waiting
import simpmusic.composeapp.generated.resources.likes_bring
import simpmusic.composeapp.generated.resources.likes_bring_description
import simpmusic.composeapp.generated.resources.likes_done
import simpmusic.composeapp.generated.resources.likes_done_some
import simpmusic.composeapp.generated.resources.likes_no_connection
import simpmusic.composeapp.generated.resources.likes_nothing
import simpmusic.composeapp.generated.resources.likes_partial
import simpmusic.composeapp.generated.resources.likes_reading
import simpmusic.composeapp.generated.resources.likes_see
import simpmusic.composeapp.generated.resources.likes_signed_out
import simpmusic.composeapp.generated.resources.likes_up_to_date
import simpmusic.composeapp.generated.resources.log_in_to_YouTube
import simpmusic.composeapp.generated.resources.playlist_name
import simpmusic.composeapp.generated.resources.retry
import simpmusic.composeapp.generated.resources.save

/** Lives in App, once: the page can be opened from Home, from Library or by sharing a link to Joseo. */
@Composable
fun PlaylistImportHost(
    importer: PlaylistImporter,
    onSeePlaylists: () -> Unit,
    onSearch: (String) -> Unit,
    onSeeLikes: () -> Unit,
    onSignIn: () -> Unit,
) {
    val visible by importer.visible.collectAsStateWithLifecycle()
    val step by importer.step.collectAsStateWithLifecycle()
    LaunchedEffect(step) {
        // Finished with the page closed: say so, without opening it over whatever the user is doing.
        if (importer.visible.value) return@LaunchedEffect
        val message =
            when (val end = step) {
                is ImportStep.Done -> doneMessage(end)
                is ImportStep.Likes -> likesMessage(end.state)
                else -> null
            } ?: return@LaunchedEffect
        showToast(
            message = message,
            duration = ToastDuration.Long,
            gravity = ToastGravity.Bottom,
        )
    }
    if (visible) {
        ImportPlaylistSheet(step, importer, onSeePlaylists, onSearch, onSeeLikes, onSignIn)
    }
}

/** Null while it is still reading. */
private suspend fun likesMessage(state: AccountLikes): String? =
    when (state) {
        is AccountLikes.Reading -> null
        is AccountLikes.Done ->
            when {
                !state.whole -> getString(Res.string.likes_partial, state.added)
                state.added == 0 -> getString(Res.string.likes_up_to_date, state.already)
                state.already == 0 -> getString(Res.string.likes_done, state.added)
                else -> getString(Res.string.likes_done_some, state.added, state.already)
            }
        AccountLikes.SignedOut -> getString(Res.string.likes_signed_out)
        AccountLikes.Nothing -> getString(Res.string.likes_nothing)
        AccountLikes.NoConnection -> getString(Res.string.likes_no_connection)
    }

private suspend fun doneMessage(done: ImportStep.Done): String {
    val total = done.found + done.missing.size + done.unsearched
    val label = done.name.ifBlank { getString(Res.string.import_unnamed) }
    done.liked?.let { liked ->
        val already = done.found - liked
        return when {
            liked == 0 -> getString(Res.string.likes_up_to_date, already)
            already <= 0 -> getString(Res.string.likes_done, liked)
            else -> getString(Res.string.likes_done_some, liked, already)
        }
    }
    done.added?.let { return if (it == 0) getString(Res.string.import_complete, label) else getString(Res.string.import_added, label, it) }
    return if (done.name.isBlank()) {
        getString(Res.string.import_done, done.found, total)
    } else {
        getString(Res.string.import_done_named, done.name, done.found, total)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportPlaylistSheet(
    step: ImportStep,
    importer: PlaylistImporter,
    onSeePlaylists: () -> Unit,
    onSearch: (String) -> Unit,
    onSeeLikes: () -> Unit,
    onSignIn: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch {
            sheetState.hide()
            importer.hide()
        }
    }
    ModalBottomSheet(
        onDismissRequest = importer::hide,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        contentColor = Color.Transparent,
        dragHandle = null,
        scrimColor = Color.Black.copy(alpha = .5f),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        SheetSurface(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))
                        .padding(horizontal = 20.dp),
            ) {
                SheetHandle()
                Text(
                    text = stringResource(Res.string.import_playlist),
                    style = typo().titleMedium,
                    modifier = Modifier.padding(top = 12.dp, bottom = 12.dp),
                )
                // Keyed on the kind of step: a moving count must not fade the page on every song.
                AnimatedContent(targetState = step, contentKey = { it::class }, label = "importStep", modifier = Modifier.animateContentSize()) { shown ->
                    ImportStepContent(
                        step = shown,
                        importer = importer,
                        onSeePlaylists = {
                            importer.hide()
                            onSeePlaylists()
                        },
                        onSearch = onSearch,
                        onClose = close,
                        onSeeLikes = {
                            importer.hide()
                            onSeeLikes()
                        },
                        onSignIn = {
                            importer.hide()
                            onSignIn()
                        },
                    )
                }
                EndOfModalBottomSheet()
            }
        }
    }
}

@Composable
internal fun ImportStepContent(
    step: ImportStep,
    importer: PlaylistImporter,
    onSeePlaylists: () -> Unit,
    onSearch: (String) -> Unit,
    onClose: () -> Unit,
    onSeeLikes: () -> Unit = {},
    onSignIn: () -> Unit = {},
) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        when (step) {
            is ImportStep.Asking -> Asking(importer)
            is ImportStep.Reading ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 28.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                    Spacer(Modifier.width(16.dp))
                    Text(text = stringResource(Res.string.import_reading), style = typo().bodyLarge)
                }
            is ImportStep.Ready -> Ready(step, importer)
            is ImportStep.Searching -> Searching(step, importer, onClose)
            is ImportStep.Done -> Done(step, importer, if (step.liked != null) onSeeLikes else onSeePlaylists, onSearch)
            is ImportStep.Failed -> Failed(step, importer)
            is ImportStep.Likes -> Likes(step.state, importer, onClose, onSeeLikes, onSignIn)
        }
    }
}

@Composable
private fun ColumnScope.Asking(importer: PlaylistImporter) {
    var text by rememberSaveable { mutableStateOf("") }
    val unnamed = stringResource(Res.string.import_unnamed)
    val scope = rememberCoroutineScope()
    val picker =
        filePickerResult { uri ->
            if (uri == null) return@filePickerResult
            scope.launch {
                val content =
                    try {
                        withContext(Dispatchers.Default) { readPickedFile(uri.toKmpUri()).decodeToString() }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Logger.w("PlaylistImporter", "Cannot read the picked file: ${e::class.simpleName}")
                        ""
                    }
                importer.read(content, unnamed)
            }
        }
    LikesRow(importer::bringLikes)
    OutlinedTextField(
        value = text,
        onValueChange = { typed ->
            // A link pasted whole needs no button: go straight to reading it.
            val pasted = typed.length - text.length > 12 && PlaylistLink.find(typed) != null
            text = typed
            if (pasted) importer.read(typed, unnamed)
        },
        label = { Text(stringResource(Res.string.import_field)) },
        maxLines = 5,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = stringResource(Res.string.import_help),
        style = typo().bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Buttons {
        FilledTonalButton(onClick = { picker.launch() }) { ButtonText(stringResource(Res.string.import_file)) }
        Button(onClick = { importer.read(text, unnamed) }, enabled = text.isNotBlank()) { ButtonText(stringResource(Res.string.import_next)) }
    }
}

/** The one source that needs neither a link nor a file. */
@Composable
private fun LikesRow(onClick: () -> Unit) {
    Row(
        modifier =
            Modifier
                .padding(bottom = 16.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(SimpIcons.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(text = stringResource(Res.string.likes_bring), style = typo().labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(
                text = stringResource(Res.string.likes_bring_description),
                style = typo().bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun ColumnScope.Likes(
    state: AccountLikes,
    importer: PlaylistImporter,
    onClose: () -> Unit,
    onSeeLikes: () -> Unit,
    onSignIn: () -> Unit,
) {
    if (state is AccountLikes.Reading) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 14.dp)) {
            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
            Spacer(Modifier.width(16.dp))
            Text(text = stringResource(Res.string.likes_reading, state.songs), style = typo().bodyLarge)
        }
        Text(
            text = stringResource(Res.string.import_background),
            style = typo().bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Buttons {
            TextButton(onClick = importer::reset) { ButtonText(stringResource(Res.string.cancel)) }
            Button(onClick = onClose) { ButtonText("OK") }
        }
        return
    }
    var message by remember(state) { mutableStateOf("") }
    LaunchedEffect(state) { message = likesMessage(state).orEmpty() }
    val done = state is AccountLikes.Done
    Verdict(
        icon = if (done) SimpIcons.CheckCircle else SimpIcons.Error,
        text = message,
        tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
    )
    Buttons {
        when (state) {
            is AccountLikes.Done -> {
                if (!state.whole) TextButton(onClick = importer::bringLikes) { ButtonText(stringResource(Res.string.retry)) }
                Button(onClick = onSeeLikes) { ButtonText(stringResource(Res.string.likes_see)) }
            }
            AccountLikes.SignedOut -> Button(onClick = onSignIn) { ButtonText(stringResource(Res.string.log_in_to_YouTube)) }
            else -> Button(onClick = importer::bringLikes) { ButtonText(stringResource(Res.string.retry)) }
        }
    }
}

@Composable
private fun ColumnScope.Ready(
    step: ImportStep.Ready,
    importer: PlaylistImporter,
) {
    val single = step.playlists.singleOrNull()
    var name by rememberSaveable(single?.name) { mutableStateOf(single?.name.orEmpty()) }
    var toLikes by rememberSaveable(single?.name) { mutableStateOf(single?.loved == true) }
    Destination(toLikes) { toLikes = it }
    if (single != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = single.cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                placeholder = rememberHolderPainter(),
                error = rememberHolderPainter(),
                fallback = rememberHolderPainter(),
                modifier = Modifier.size(84.dp).clip(RoundedCornerShape(12.dp)),
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                if (toLikes) {
                    // Nothing gets this name: the songs go to the likes one by one.
                    Text(text = single.name, style = typo().titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                } else {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(Res.string.playlist_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text(
                    text = stringResource(Res.string.import_songs, single.songs.size),
                    style = typo().bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        if (single.exact != null) {
            Text(
                text = stringResource(Res.string.import_shared),
                style = typo().bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
            )
            SongPreview(single.exact.songs)
        }
        if (single.partial) {
            Text(
                text = stringResource(Res.string.import_partial, single.songs.size),
                style = typo().bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier =
                    Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(12.dp))
                        .padding(12.dp),
            )
        }
    } else {
        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp)) {
            items(step.playlists) { list ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(text = list.name, style = typo().labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(
                        text = stringResource(Res.string.import_songs, list.songs.size),
                        style = typo().bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    Buttons {
        TextButton(onClick = importer::reset) { ButtonText(stringResource(Res.string.cancel)) }
        Button(onClick = { importer.start(step.playlists, name, toLikes) }) { ButtonText(stringResource(if (single?.exact != null) Res.string.save else Res.string.import_go)) }
    }
}

/** Where the songs go: a playlist of their own, or one by one to Favorites. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Destination(
    toLikes: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Text(
        text = stringResource(Res.string.import_to),
        style = typo().bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 6.dp),
    )
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        listOf(false to Res.string.import_to_playlist, true to Res.string.import_to_likes).forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = toLikes == value,
                onClick = { onChange(value) },
                shape = SegmentedButtonDefaults.itemShape(index, 2),
            ) { ButtonText(stringResource(label)) }
        }
    }
}

@Composable
private fun SongPreview(songs: List<ImportSong>) {
    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)) {
        items(songs, key = { it.videoId }) { song ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                AsyncImage(
                    model = song.thumbnails,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    placeholder = rememberHolderPainter(),
                    error = rememberHolderPainter(),
                    fallback = rememberHolderPainter(),
                    modifier = Modifier.size(40.dp).clip(ArtworkShape),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(text = song.title, style = typo().labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = song.artistName.orEmpty().joinToString(),
                        style = typo().bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Searching(
    step: ImportStep.Searching,
    importer: PlaylistImporter,
    onClose: () -> Unit,
) {
    Text(text = stringResource(Res.string.import_searching, step.done, step.total), style = typo().bodyLarge)
    LinearProgressIndicator(
        progress = { if (step.total > 0) step.done.toFloat() / step.total else 0f },
        modifier = Modifier.padding(vertical = 14.dp).fillMaxWidth().height(6.dp),
    )
    Text(
        text = stringResource(if (step.waiting) Res.string.import_waiting else Res.string.import_background),
        style = typo().bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Buttons {
        TextButton(onClick = importer::reset) { ButtonText(stringResource(Res.string.cancel)) }
        Button(onClick = onClose) { ButtonText("OK") }
    }
}

@Composable
private fun ColumnScope.Done(
    step: ImportStep.Done,
    importer: PlaylistImporter,
    onSeePlaylists: () -> Unit,
    onSearch: (String) -> Unit,
) {
    var message by remember(step) { mutableStateOf("") }
    LaunchedEffect(step) { message = doneMessage(step) }
    Verdict(SimpIcons.CheckCircle, message, MaterialTheme.colorScheme.primary)
    if (step.unsearched > 0) {
        Text(
            text = stringResource(Res.string.import_unsearched, step.unsearched),
            style = typo().bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
    if (step.missing.isNotEmpty() || step.doubtful.isNotEmpty()) {
        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
            if (step.missing.isNotEmpty()) {
                item { SongsTitle(stringResource(Res.string.import_missing)) }
                items(step.missing) { song -> SongToSearch(song, onSearch) }
            }
            if (step.doubtful.isNotEmpty()) {
                item { SongsTitle(stringResource(Res.string.import_doubtful)) }
                items(step.doubtful) { song -> SongToSearch(song, onSearch) }
            }
        }
    }
    Buttons {
        TextButton(onClick = importer::reset) { ButtonText(stringResource(Res.string.import_again)) }
        Button(onClick = onSeePlaylists) {
            ButtonText(stringResource(if (step.liked != null) Res.string.likes_see else Res.string.import_see_playlists))
        }
    }
}

@Composable
private fun SongsTitle(text: String) = Text(text = text, style = typo().labelMedium, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))

/** A tap looks the song up in Search, where its menu adds it to any playlist. */
@Composable
private fun SongToSearch(
    song: String,
    onSearch: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onSearch(song.replace(" · ", " ")) }.heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = song, style = typo().bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Icon(SimpIcons.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ColumnScope.Failed(
    step: ImportStep.Failed,
    importer: PlaylistImporter,
) {
    Verdict(
        icon = SimpIcons.Error,
        text =
            stringResource(
                when (step.problem) {
                    ImportProblem.NOT_A_LIST -> Res.string.import_not_a_list
                    ImportProblem.NOT_PUBLIC -> Res.string.import_not_public
                    ImportProblem.NO_CONNECTION -> Res.string.import_no_connection
                },
            ),
        tint = MaterialTheme.colorScheme.error,
    )
    Buttons {
        Button(onClick = importer::reset) { ButtonText(stringResource(Res.string.retry)) }
    }
}

@Composable
private fun Verdict(
    icon: ImageVector,
    text: String,
    tint: Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(12.dp))
        Text(text = text, style = typo().bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun Buttons(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

// The app's text styles carry their own colour, which would win over the button's.
@Composable
private fun ButtonText(text: String) = Text(text = text, style = typo().labelMedium, color = LocalContentColor.current, textAlign = TextAlign.Center)
