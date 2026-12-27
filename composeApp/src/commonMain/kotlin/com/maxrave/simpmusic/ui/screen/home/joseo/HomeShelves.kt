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


package com.maxrave.simpmusic.ui.screen.home.joseo

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.maxrave.domain.data.entities.SongEntity
import com.maxrave.domain.utils.connectArtists
import com.maxrave.simpmusic.escritorio.onRightClick
import com.maxrave.simpmusic.home.DailyMix
import com.maxrave.simpmusic.home.FlowMood
import com.maxrave.simpmusic.sala.SalaStyle
import com.maxrave.simpmusic.ui.component.joseo.CoverActions
import com.maxrave.simpmusic.ui.component.joseo.SHELF_EDGE
import com.maxrave.simpmusic.ui.component.joseo.ShelfCover
import com.maxrave.simpmusic.ui.component.joseo.ShelfHeader
import com.maxrave.simpmusic.ui.component.joseo.SubtitleText
import com.maxrave.simpmusic.ui.component.joseo.TitleText
import com.maxrave.simpmusic.ui.component.joseo.glassCard
import com.maxrave.simpmusic.ui.component.rememberHolderPainter
import com.maxrave.simpmusic.ui.icon.GraphicEq
import com.maxrave.simpmusic.ui.icon.MoreVert
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.theme.typo
import com.maxrave.simpmusic.viewModel.HomeDaily
import org.jetbrains.compose.resources.stringResource
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.flow_flow
import simpmusic.composeapp.generated.resources.flow_moods
import simpmusic.composeapp.generated.resources.flow_styles
import simpmusic.composeapp.generated.resources.home_and_similar
import simpmusic.composeapp.generated.resources.home_by
import simpmusic.composeapp.generated.resources.home_daily
import simpmusic.composeapp.generated.resources.home_inspired
import simpmusic.composeapp.generated.resources.home_like
import simpmusic.composeapp.generated.resources.home_song_options
import simpmusic.composeapp.generated.resources.home_with

// Added for Joseo: the shelves of Home that start endless music with one tap.

/** Room for larger pictures: a computer's window or a tablet. */
internal val isWide: Boolean
    @Composable get() = LocalWindowInfo.current.containerDpSize.width > 700.dp

/** What a circle's column has over its picture, for the long names. */
private val NAME_ROOM = 16.dp

// ── Flow ──

/** The circles: Flow and its moods, or the styles. [starting] is being prepared and [on] is playing. */
@Composable
internal fun FlowShelf(
    starting: String?,
    on: String?,
    onMood: (FlowMood) -> Unit,
    onStyle: (SalaStyle) -> Unit,
    /** Someone with no songs yet has no taste to go by, but a style they can name. */
    stylesFirst: Boolean = false,
) {
    var styles by rememberSaveable { mutableStateOf(stylesFirst) }
    val moodsRow = rememberLazyListState()
    val stylesRow = rememberLazyListState()
    val size = if (isWide) 108.dp else 76.dp
    Column {
        ShelfHeader(
            title = stringResource(Res.string.flow_flow),
            scroll = if (styles) stylesRow else moodsRow,
            trailing = { MoodsOrStyles(styles) { styles = it } },
        )
        LazyRow(
            state = if (styles) stylesRow else moodsRow,
            contentPadding = PaddingValues(horizontal = SHELF_EDGE - NAME_ROOM / 2),
            horizontalArrangement = Arrangement.spacedBy(if (isWide) 6.dp else 0.dp),
        ) {
            if (styles) {
                itemsIndexed(SalaStyle.entries, key = { _, style -> style.id }) { index, style ->
                    val id = "style:${style.id}"
                    val (from, to) = STYLE_COLOURS[index % STYLE_COLOURS.size]
                    Circle(size, stringResource(style.label), null, from, to, starting == id, on == id) { onStyle(style) }
                }
            } else {
                items(FlowMood.entries, key = { it.name }) { mood ->
                    val id = mood.stationId
                    Circle(size, stringResource(mood.label), mood.icon, mood.from, mood.to, starting == id, on == id) { onMood(mood) }
                }
            }
        }
    }
}

@Composable
private fun MoodsOrStyles(
    styles: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(Modifier.glassCard(CircleShape).padding(3.dp)) {
        listOf(false to Res.string.flow_moods, true to Res.string.flow_styles).forEach { (value, label) ->
            val chosen = styles == value
            Text(
                text = stringResource(label),
                style = typo().bodySmall,
                color = if (chosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier =
                    Modifier
                        .clip(CircleShape)
                        .background(if (chosen) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable(role = Role.Tab) { onChange(value) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
            )
        }
    }
}

/** A mood has its picture inside and its name below; a style, only its name. */
@Composable
private fun Circle(
    size: Dp,
    name: String,
    icon: ImageVector?,
    from: Color,
    to: Color,
    starting: Boolean,
    on: Boolean,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Column(
        modifier =
            Modifier
                .width(size + NAME_ROOM)
                .hoverable(source)
                .clip(RoundedCornerShape(topStart = size / 2, topEnd = size / 2, bottomStart = 12.dp, bottomEnd = 12.dp))
                .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier =
                Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(from, to)))
                    .background(Color.White.copy(alpha = if (hovered) 0.14f else 0f)),
            contentAlignment = Alignment.Center,
        ) {
            when {
                starting -> CircularProgressIndicator(Modifier.size(size * 0.36f), color = Color.White, strokeWidth = 3.dp)
                on -> Icon(SimpIcons.GraphicEq, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.46f))
                icon != null -> Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.46f))
                else ->
                    Text(
                        text = name,
                        style = typo().labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
            }
        }
        if (icon != null) {
            Text(
                text = name,
                style = typo().bodySmall,
                fontWeight = FontWeight.Medium,
                color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            Spacer(Modifier.height(8.dp))
        }
    }
}

private val STYLE_COLOURS =
    listOf(
        Color(0xFFFF8A00) to Color(0xFFE52E71),
        Color(0xFF7F7FD5) to Color(0xFF3F2B96),
        Color(0xFF546E7A) to Color(0xFF1C2B36),
        Color(0xFF00B4DB) to Color(0xFF0062A3),
        Color(0xFFFF6FB5) to Color(0xFFB5179E),
        Color(0xFFE0A82E) to Color(0xFF8A5A00),
        Color(0xFF8E54E9) to Color(0xFF4A00E0),
        Color(0xFFE53935) to Color(0xFF7B1010),
        Color(0xFF43B692) to Color(0xFF14695A),
        Color(0xFFB06AB3) to Color(0xFF4568DC),
    )

// ── Mixes of songs ──

/** Three rows of songs; each starts its own mix. On a computer three fit side by side. */
@Composable
internal fun InspiredShelf(
    songs: List<SongEntity>,
    playingId: String?,
    onPlay: (SongEntity) -> Unit,
    onMenu: (SongEntity) -> Unit,
) {
    val rows = minOf(3, songs.size)
    val grid = rememberLazyGridState()
    Column {
        ShelfHeader(stringResource(Res.string.home_inspired), scroll = grid)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val room = maxWidth - SHELF_EDGE * 2
            val across = (room / 300.dp).toInt().coerceIn(1, 4)
            // One column leaves the edge of the next in sight, so it is seen to scroll.
            val tile = if (across == 1) (room - 28.dp).coerceAtMost(420.dp) else (room - GAP * (across - 1)) / across
            LazyHorizontalGrid(
                rows = GridCells.Fixed(rows),
                state = grid,
                modifier = Modifier.fillMaxWidth().height(TILE * rows + GAP * (rows - 1)),
                contentPadding = PaddingValues(horizontal = SHELF_EDGE),
                horizontalArrangement = Arrangement.spacedBy(GAP),
                verticalArrangement = Arrangement.spacedBy(GAP),
            ) {
                items(songs, key = { it.videoId }) { song ->
                    MixTile(song, song.videoId == playingId, Modifier.width(tile), { onPlay(song) }, { onMenu(song) })
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MixTile(
    song: SongEntity,
    playing: Boolean,
    modifier: Modifier,
    onPlay: () -> Unit,
    onMenu: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Row(
        modifier =
            modifier
                .height(TILE)
                .hoverable(source)
                .glassCard(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (hovered) 0.06f else 0f))
                .combinedClickable(onClick = onPlay, onLongClick = onMenu)
                .onRightClick(onMenu),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(TILE)) {
            ShelfCover(song.thumbnails, rememberHolderPainter(square = true), Modifier.fillMaxSize())
            if (hovered || playing) CoverActions(playing = playing)
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            TitleText(song.title)
            SubtitleText(stringResource(Res.string.home_by, song.artistName.orEmpty().connectArtists()))
        }
        IconButton(onClick = onMenu) {
            Icon(
                SimpIcons.MoreVert,
                contentDescription = stringResource(Res.string.home_song_options),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private val TILE = 60.dp
private val GAP = 10.dp

// ── Made for you ──

@Composable
internal fun DailyShelf(
    mixes: List<HomeDaily>,
    starting: String?,
    on: String?,
    onPlay: (DailyMix) -> Unit,
) {
    val row = rememberLazyListState()
    val size = if (isWide) 188.dp else 164.dp
    Column {
        ShelfHeader(stringResource(Res.string.home_daily), scroll = row)
        LazyRow(
            state = row,
            contentPadding = PaddingValues(horizontal = SHELF_EDGE),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(mixes, key = { _, daily -> daily.mix.id }) { index, daily ->
                val id = "daily:${daily.mix.id}"
                DailyCard(daily, size, DAILY_COLOURS[index % DAILY_COLOURS.size], starting == id, on == id) { onPlay(daily.mix) }
            }
        }
    }
}

/** A cover of our own: one bright colour, the name in black and who sounds in it, in circles. */
@Composable
private fun DailyCard(
    daily: HomeDaily,
    size: Dp,
    colour: Color,
    starting: Boolean,
    on: Boolean,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Column(
        Modifier
            .width(size)
            .hoverable(source)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Box(Modifier.size(size).clip(RoundedCornerShape(16.dp)).background(colour)) {
            Text(
                text = daily.mix.title,
                color = Color.Black,
                fontWeight = FontWeight.Black,
                fontSize = if (daily.mix.title.length > 12) 20.sp else 25.sp,
                lineHeight = 1.08.em,
                fontFamily = typo().titleLarge.fontFamily,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp),
            )
            Faces(daily.pictures, size, colour, Modifier.align(Alignment.BottomStart))
            if (starting) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White)
                }
            } else if (hovered || on) {
                CoverActions(playing = on)
            }
        }
        Spacer(Modifier.height(8.dp))
        val names = daily.artists.joinToString(", ")
        Text(
            text =
                when {
                    names.isEmpty() -> stringResource(Res.string.home_and_similar)
                    daily.mix.channelId == null -> stringResource(Res.string.home_with, names)
                    else -> stringResource(Res.string.home_like, names)
                },
            style = typo().bodySmall,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
    }
}

/** The first one large in the corner and the others leaning on it. */
@Composable
private fun Faces(
    pictures: List<String>,
    size: Dp,
    ring: Color,
    modifier: Modifier,
) {
    val places = listOf(Triple(0.04f, 0.42f, 0.54f), Triple(0.50f, 0.58f, 0.38f), Triple(0.70f, 0.34f, 0.27f))
    Box(modifier.size(size)) {
        // The first is drawn last, on top.
        pictures.zip(places).reversed().forEach { (picture, place) ->
            val (x, y, width) = place
            ShelfCover(
                picture,
                rememberHolderPainter(square = true),
                Modifier
                    .offset(size * x, size * y)
                    .size(size * width)
                    .clip(CircleShape)
                    .background(ring)
                    .padding(3.dp)
                    .clip(CircleShape),
            )
        }
    }
}

private val DAILY_COLOURS =
    listOf(
        Color(0xFFB8F34A),
        Color(0xFFFFB3D9),
        Color(0xFF6FE7F2),
        Color(0xFFFFC44D),
        Color(0xFFC9A7FF),
        Color(0xFFFF8F70),
        Color(0xFF7CF0B4),
        Color(0xFF9EC5FF),
    )
