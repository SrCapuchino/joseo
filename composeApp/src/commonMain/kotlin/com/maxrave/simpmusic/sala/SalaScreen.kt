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
package com.maxrave.simpmusic.sala

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.maxrave.simpmusic.expect.copyToClipboard
import com.maxrave.simpmusic.expect.shareUrl
import com.maxrave.simpmusic.expect.ui.RoomQrScanner
import com.maxrave.simpmusic.expect.ui.VerticalScrollBar
import com.maxrave.simpmusic.ui.component.Chip
import com.maxrave.simpmusic.ui.component.EndOfPage
import com.maxrave.simpmusic.ui.component.QrCodeImage
import com.maxrave.simpmusic.ui.component.joseo.SHELF_EDGE
import com.maxrave.simpmusic.ui.component.joseo.ShelfCover
import com.maxrave.simpmusic.ui.component.joseo.glassCard
import com.maxrave.simpmusic.ui.component.rememberHolderPainter
import com.maxrave.simpmusic.ui.icon.Add
import com.maxrave.simpmusic.ui.icon.ArrowBackIosNew
import com.maxrave.simpmusic.ui.icon.ArrowForwardIos
import com.maxrave.simpmusic.ui.icon.Close
import com.maxrave.simpmusic.ui.icon.ContentCopy
import com.maxrave.simpmusic.ui.icon.GraphicEq
import com.maxrave.simpmusic.ui.icon.Groups
import com.maxrave.simpmusic.ui.icon.QrCode2
import com.maxrave.simpmusic.ui.icon.QrCodeScanner
import com.maxrave.simpmusic.ui.icon.Share
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.navigation.destination.home.ListenTogetherDestination
import com.maxrave.simpmusic.ui.navigation.destination.search.SearchDestination
import com.maxrave.simpmusic.ui.theme.ArtworkShape
import com.maxrave.simpmusic.ui.theme.typo
import com.maxrave.simpmusic.utils.ROOM_CODE_LENGTH
import com.maxrave.simpmusic.utils.listenTogetherLink
import com.maxrave.simpmusic.utils.roomCodeFromText
import kotlinx.coroutines.launch
import multiplatform.network.cmptoast.ToastDuration
import multiplatform.network.cmptoast.ToastGravity
import multiplatform.network.cmptoast.showToast
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.cancel
import simpmusic.composeapp.generated.resources.room
import simpmusic.composeapp.generated.resources.room_add
import simpmusic.composeapp.generated.resources.room_added
import simpmusic.composeapp.generated.resources.room_added_by
import simpmusic.composeapp.generated.resources.room_already
import simpmusic.composeapp.generated.resources.room_auto
import simpmusic.composeapp.generated.resources.room_banner
import simpmusic.composeapp.generated.resources.room_banner_hint
import simpmusic.composeapp.generated.resources.room_code
import simpmusic.composeapp.generated.resources.room_copied
import simpmusic.composeapp.generated.resources.room_cut
import simpmusic.composeapp.generated.resources.room_entering
import simpmusic.composeapp.generated.resources.room_filling
import simpmusic.composeapp.generated.resources.room_free
import simpmusic.composeapp.generated.resources.room_intro
import simpmusic.composeapp.generated.resources.room_join
import simpmusic.composeapp.generated.resources.room_leave
import simpmusic.composeapp.generated.resources.room_leave_question
import simpmusic.composeapp.generated.resources.room_mood
import simpmusic.composeapp.generated.resources.room_name
import simpmusic.composeapp.generated.resources.room_no_server
import simpmusic.composeapp.generated.resources.room_not_found
import simpmusic.composeapp.generated.resources.room_open
import simpmusic.composeapp.generated.resources.room_or
import simpmusic.composeapp.generated.resources.room_qr
import simpmusic.composeapp.generated.resources.room_queue
import simpmusic.composeapp.generated.resources.room_list_added
import simpmusic.composeapp.generated.resources.room_remove
import simpmusic.composeapp.generated.resources.room_remove_mine
import simpmusic.composeapp.generated.resources.room_scan
import simpmusic.composeapp.generated.resources.room_scan_bad
import simpmusic.composeapp.generated.resources.room_server_note
import simpmusic.composeapp.generated.resources.room_share
import simpmusic.composeapp.generated.resources.room_share_text
import simpmusic.composeapp.generated.resources.room_skip_asked
import simpmusic.composeapp.generated.resources.room_styles
import simpmusic.composeapp.generated.resources.room_waiting

// Added for Joseo.

/** What a room tells the user, wherever they are in the app. */
internal suspend fun sayNews(news: SalaNews) =
    toast(
        getString(
            when (news) {
                SalaNews.ADDED -> Res.string.room_added
                SalaNews.LIST_ADDED -> Res.string.room_list_added
                SalaNews.ALREADY_PLAYING -> Res.string.room_already
                SalaNews.NO_SERVER -> Res.string.room_no_server
                SalaNews.NOT_FOUND -> Res.string.room_not_found
                SalaNews.CUT -> Res.string.room_cut
                SalaNews.SKIP_ASKED -> Res.string.room_skip_asked
            },
        ),
    )

private fun toast(text: String) = showToast(message = text, duration = ToastDuration.Short, gravity = ToastGravity.Bottom)

/** Everything the page can do. Empty by default, so the page can be drawn on its own. */
internal class SalaActions(
    val onBack: () -> Unit = {},
    val onOpen: (name: String) -> Unit = {},
    val onJoin: (code: String, name: String) -> Unit = { _, _ -> },
    val onLeave: () -> Unit = {},
    val onAjustes: (SalaAjustes) -> Unit = {},
    val onAddSongs: () -> Unit = {},
    val onRemove: (songId: String) -> Unit = {},
    val onRemoveMine: () -> Unit = {},
)

@Composable
fun SalaScreen(
    navController: NavController,
    innerPadding: PaddingValues,
    sala: Sala = koinInject(),
) {
    val state by sala.state.collectAsStateWithLifecycle()
    val invitation by sala.invitation.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { if (name == null) name = sala.savedName() }
    val actions =
        remember(navController, sala) {
            SalaActions(
                onBack = { navController.navigateUp() },
                onOpen = sala::open,
                onJoin = sala::join,
                onLeave = sala::leave,
                onAjustes = sala::setAjustes,
                onAddSongs = { navController.navigate(SearchDestination) { launchSingleTop = true } },
                onRemove = sala::remove,
                onRemoveMine = sala::removeMine,
            )
        }
    // The field starts with the saved name; before it is read there is nothing to start with.
    name?.let { SalaPage(state, savedName = it, invitation = invitation, actions = actions, bottom = innerPadding) }
}

@Composable
internal fun SalaPage(
    state: SalaState,
    savedName: String,
    invitation: String?,
    actions: SalaActions,
    bottom: PaddingValues = PaddingValues(),
) {
    var leaving by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = actions.onBack) {
                Icon(SimpIcons.ArrowBackIosNew, contentDescription = null, tint = MaterialTheme.colorScheme.onBackground)
            }
            Text(
                text = stringResource(Res.string.room),
                style = typo().titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            if (state.active) {
                TextButton(onClick = { leaving = true }) { Text(stringResource(Res.string.room_leave), color = LocalContentColor.current) }
            }
        }
        if (state.active) {
            InRoom(state, savedName, actions, bottom)
        } else {
            Entrance(state.busy, savedName, invitation, actions, bottom)
        }
    }
    if (leaving) {
        AlertDialog(
            onDismissRequest = { leaving = false },
            text = { Text(stringResource(Res.string.room_leave_question), style = typo().titleSmall) },
            confirmButton = {
                TextButton(onClick = {
                    leaving = false
                    actions.onLeave()
                }) { Text(stringResource(Res.string.room_leave), color = LocalContentColor.current) }
            },
            dismissButton = {
                TextButton(onClick = { leaving = false }) { Text(stringResource(Res.string.cancel), color = LocalContentColor.current) }
            },
        )
    }
}

@Composable
private fun Entrance(
    busy: Boolean,
    savedName: String,
    invitation: String?,
    actions: SalaActions,
    bottom: PaddingValues,
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var name by rememberSaveable { mutableStateOf(savedName) }
    var code by rememberSaveable(invitation) { mutableStateOf(invitation.orEmpty()) }
    var scanning by remember { mutableStateOf(false) }
    val named = name.isNotBlank()
    val join = { if (named && !busy && code.length == ROOM_CODE_LENGTH) actions.onJoin(code, name) }

    val openRoom: LazyListScope.() -> Unit = {
        item(key = "open") {
            Button(onClick = { actions.onOpen(name) }, enabled = named && !busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Icon(SimpIcons.Groups, contentDescription = null, tint = LocalContentColor.current)
                Spacer(Modifier.size(10.dp))
                Text(stringResource(Res.string.room_open), style = typo().titleSmall, color = LocalContentColor.current)
            }
        }
    }
    LazyColumn(
        state = listState,
        // A form as wide as a computer's window reads badly.
        modifier = Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 600.dp),
        contentPadding = PaddingValues(start = SHELF_EDGE, end = SHELF_EDGE, top = 8.dp, bottom = bottom.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "intro") {
            Text(
                text = stringResource(Res.string.room_intro),
                style = typo().bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item(key = "name") {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(24) },
                label = { Text(stringResource(Res.string.room_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        // Someone who comes with a code came to enter that room.
        if (invitation == null) openRoom()
        item(key = "code") {
            Column(
                modifier = Modifier.fillMaxWidth().glassCard(RoundedCornerShape(20.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(Res.string.room_or), style = typo().titleSmall, color = MaterialTheme.colorScheme.onSurface)
                OutlinedTextField(
                    value = code,
                    onValueChange = { typed ->
                        // The whole invitation pasted: the code is in there.
                        code = invitedCode(typed) ?: typed.uppercase().filter { it.isLetterOrDigit() }.take(ROOM_CODE_LENGTH)
                    },
                    label = { Text(stringResource(Res.string.room_code)) },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { scanning = true }) {
                            Icon(SimpIcons.QrCodeScanner, contentDescription = stringResource(Res.string.room_scan))
                        }
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { join() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                FilledTonalButton(
                    onClick = { join() },
                    enabled = named && !busy && code.length == ROOM_CODE_LENGTH,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) { Text(stringResource(Res.string.room_join), style = typo().titleSmall, color = LocalContentColor.current) }
            }
        }
        if (invitation != null) openRoom()
        if (busy) {
            item(key = "busy") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(12.dp))
                    Text(stringResource(Res.string.room_entering), style = typo().bodyMedium)
                }
            }
        }
        item(key = "note") {
            Text(
                text = stringResource(Res.string.room_server_note),
                style = typo().bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    if (scanning) {
        RoomQrScanner(
            onRoomCode = {
                scanning = false
                code = it
                if (named) actions.onJoin(it, name)
            },
            onUnreadable = { scope.launch { toast(getString(Res.string.room_scan_bad)) } },
            onDismiss = { scanning = false },
        )
    }
}

private val WIDE_ROOM = 840.dp

/** The code inside a pasted invitation or link; null for something typed by hand. */
internal fun invitedCode(text: String): String? {
    if (text.trim().length <= ROOM_CODE_LENGTH) return null
    return roomCodeFromText(text) ?: INVITED_CODE.findAll(text).lastOrNull()?.value
}

/** As the server writes them: capitals and digits, on their own. */
private val INVITED_CODE = Regex("(?<![A-Za-z0-9])[A-Z0-9]{$ROOM_CODE_LENGTH}(?![A-Za-z0-9])")

@Composable
private fun InRoom(
    state: SalaState,
    myName: String,
    actions: SalaActions,
    bottom: PaddingValues,
) {
    val listState = rememberLazyListState()
    val queueState = rememberLazyListState()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // On a computer the queue gets a column of its own.
        val wide = maxWidth >= WIDE_ROOM
        val padding = PaddingValues(top = 4.dp, bottom = bottom.calculateBottomPadding())
        if (wide) {
            val half = maxWidth * 0.45f
            Box(Modifier.padding(start = half).fillMaxSize()) {
                LazyColumn(state = queueState, modifier = Modifier.fillMaxSize(), contentPadding = padding) {
                    salaQueue(state, myName, actions.onRemove, actions.onRemoveMine)
                    item(key = "end") { EndOfPage(withoutCredit = true) }
                }
                VerticalScrollBar(queueState)
            }
        }
        LazyColumn(state = listState, modifier = if (wide) Modifier.fillMaxHeight().fillMaxWidth(0.45f) else Modifier.fillMaxSize(), contentPadding = padding) {
            item(key = "code") { CodeCard(state, Modifier.padding(horizontal = SHELF_EDGE)) }
            item(key = "mood") {
                ChipRow(stringResource(Res.string.room_mood), SalaMood.entries, { stringResource(it.label) }, { it == state.ajustes.mood }) { mood ->
                    actions.onAjustes(state.ajustes.copy(mood = mood.takeIf { it != state.ajustes.mood }))
                }
            }
            item(key = "styles") {
                ChipRow(stringResource(Res.string.room_styles), SalaStyle.entries, { stringResource(it.label) }, { it in state.ajustes.styles }) { style ->
                    val styles = state.ajustes.styles
                    actions.onAjustes(state.ajustes.copy(styles = if (style in styles) styles - style else styles + style))
                }
            }
            if (state.ajustes.isEmpty) {
                item(key = "free") {
                    Text(
                        text = stringResource(Res.string.room_free),
                        style = typo().bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = SHELF_EDGE).padding(top = 6.dp),
                    )
                }
            }
            item(key = "add") {
                Button(
                    onClick = actions.onAddSongs,
                    modifier = Modifier.padding(horizontal = SHELF_EDGE).padding(top = 16.dp, bottom = 8.dp).fillMaxWidth().height(48.dp),
                ) {
                    Icon(SimpIcons.Add, contentDescription = null, tint = LocalContentColor.current)
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(Res.string.room_add), style = typo().titleSmall, color = LocalContentColor.current)
                }
            }
            if (!wide) salaQueue(state, myName, actions.onRemove, actions.onRemoveMine)
            item(key = "end") { EndOfPage(withoutCredit = true) }
        }
        if (!wide) VerticalScrollBar(listState)
    }
}

@Composable
private fun CodeCard(
    state: SalaState,
    modifier: Modifier,
) {
    val code = state.code.orEmpty()
    val scope = rememberCoroutineScope()
    var showQr by rememberSaveable { mutableStateOf(false) }
    val invitation = stringResource(Res.string.room_share_text, code)
    val copied = stringResource(Res.string.room_copied)
    val title = stringResource(Res.string.room)
    Column(modifier.fillMaxWidth().glassCard(RoundedCornerShape(20.dp)).padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        copyToClipboard(title, code)
                        scope.launch { toast(copied) }
                    }.padding(vertical = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(Res.string.room_code), style = typo().bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.size(6.dp))
                    Icon(SimpIcons.ContentCopy, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                }
                Text(
                    text = code,
                    style = typo().titleLarge.copy(letterSpacing = 0.12.em),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
            IconButton(onClick = { showQr = !showQr }) {
                Icon(SimpIcons.QrCode2, contentDescription = stringResource(Res.string.room_qr), tint = MaterialTheme.colorScheme.onSurface)
            }
            IconButton(onClick = { shareUrl(title, invitation) }) {
                Icon(SimpIcons.Share, contentDescription = stringResource(Res.string.room_share), tint = MaterialTheme.colorScheme.onSurface)
            }
        }
        AnimatedVisibility(showQr) {
            Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                QrCodeImage(listenTogetherLink(code), Modifier.size(200.dp))
            }
        }
        Row(
            modifier = Modifier.padding(top = 10.dp).fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.members.forEach { member ->
                Row(
                    modifier =
                        Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (member.isConnected) 0.10f else 0.04f))
                            .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Initial(member.username, 26)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = member.username,
                        style = typo().labelMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (member.isConnected) 1f else 0.5f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun Initial(
    name: String,
    size: Int,
) {
    val colors = MaterialTheme.colorScheme
    val (back, front) =
        listOf(colors.primary to colors.onPrimary, colors.tertiary to colors.onTertiary, colors.secondary to colors.onSecondary)[name.hashCode().mod(3)]
    Box(Modifier.size(size.dp).clip(CircleShape).background(back), contentAlignment = Alignment.Center) {
        Text(name.trim().take(1).uppercase(), style = typo().labelMedium, color = front, maxLines = 1)
    }
}

@Composable
private fun <T> ChipRow(
    title: String,
    entries: List<T>,
    label: @Composable (T) -> String,
    selected: (T) -> Boolean,
    onTap: (T) -> Unit,
) {
    Column(Modifier.padding(top = 16.dp)) {
        Text(
            text = title,
            style = typo().titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = SHELF_EDGE),
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = SHELF_EDGE),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) { entries.forEach { entry -> Chip(isSelected = selected(entry), text = label(entry)) { onTap(entry) } } }
    }
}

private const val MANY_OF_MINE = 3

/** The song sounding and what follows, with who asked for each. Also the player's Queue tab in a room. */
internal fun LazyListScope.salaQueue(
    state: SalaState,
    myName: String,
    onRemove: (String) -> Unit,
    onRemoveMine: () -> Unit,
) {
    val playing = state.playing
    item(key = "playing") {
        if (playing == null) {
            Quiet(stringResource(Res.string.room_waiting))
        } else {
            SalaRow(playing, isPlaying = true, onRemove = null)
        }
    }
    item(key = "next") {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = SHELF_EDGE, end = 8.dp, top = 8.dp).heightIn(min = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.room_queue),
                style = typo().titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            // One tap to take back a playlist put by mistake. One or two songs have their own crosses.
            if (state.upcoming.count { it.by == myName } >= MANY_OF_MINE) {
                TextButton(onClick = onRemoveMine) {
                    Text(stringResource(Res.string.room_remove_mine), style = typo().bodySmall, color = LocalContentColor.current)
                }
            }
        }
    }
    if (state.upcoming.isEmpty()) item(key = "filling") { Quiet(stringResource(Res.string.room_filling)) }
    items(state.upcoming.distinctBy { it.id }, key = { "song " + it.id }) { song ->
        SalaRow(
            song = song,
            isPlaying = false,
            // The one who opened the room looks after the whole queue, the others after what they asked for.
            onRemove = if (state.isHost || song.by == myName) ({ onRemove(song.id) }) else null,
            modifier = Modifier.animateItem(),
        )
    }
}

@Composable
private fun Quiet(text: String) =
    Text(
        text = text,
        style = typo().bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = SHELF_EDGE, vertical = 12.dp),
    )

@Composable
private fun SalaRow(
    song: SalaSong,
    isPlaying: Boolean,
    onRemove: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth().padding(start = SHELF_EDGE, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center) {
            ShelfCover(song.cover, rememberHolderPainter(square = true), Modifier.size(48.dp).clip(ArtworkShape))
            if (isPlaying) {
                Box(Modifier.size(48.dp).clip(ArtworkShape).background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                    Icon(SimpIcons.GraphicEq, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
            Text(song.title, style = typo().titleSmall, color = colors.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, style = typo().bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (song.by != null) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(colors.primary))
                    Spacer(Modifier.size(6.dp))
                    Text(
                        stringResource(Res.string.room_added_by, song.by),
                        style = typo().bodySmall,
                        color = colors.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else if (isPlaying) {
                Text(stringResource(Res.string.room_auto), style = typo().bodySmall, color = colors.onSurfaceVariant, maxLines = 1)
            }
        }
        if (onRemove != null) {
            IconButton(onClick = onRemove) {
                Icon(SimpIcons.Close, contentDescription = stringResource(Res.string.room_remove), tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** The player's Queue tab while in a room. */
@Composable
internal fun SalaPlayerQueue(
    state: SalaState,
    sala: Sala = koinInject(),
) {
    val listState = rememberLazyListState()
    val myName = remember(state.code) { sala.myName() }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) { salaQueue(state, myName, sala::remove, sala::removeMine) }
        VerticalScrollBar(listState)
    }
}

/** A reminder on Home and Search that whatever is tapped goes to the room. Nothing outside one. */
@Composable
fun SalaBanner(
    navController: NavController,
    modifier: Modifier = Modifier,
    sala: Sala = koinInject(),
) {
    val state by sala.state.collectAsStateWithLifecycle()
    AnimatedVisibility(visible = state.active, modifier = modifier) {
        SalaBannerRow(state) { navController.navigate(ListenTogetherDestination) { launchSingleTop = true } }
    }
}

@Composable
internal fun SalaBannerRow(
    state: SalaState,
    onClick: () -> Unit,
) {
    // Kept while the banner folds away, when the room is already gone.
    val code = remember { mutableStateOf(state.code.orEmpty()) }.also { if (state.code != null) it.value = state.code }.value
    Row(
        modifier =
            Modifier
                .padding(horizontal = SHELF_EDGE, vertical = 6.dp)
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .glassCard(RoundedCornerShape(16.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Pill(SimpIcons.Groups)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = stringResource(Res.string.room_banner, code) + " · " + state.members.size,
                style = typo().labelMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(Res.string.room_banner_hint),
                style = typo().bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(SimpIcons.ArrowForwardIos, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun Pill(icon: ImageVector) =
    Box(Modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
    }
