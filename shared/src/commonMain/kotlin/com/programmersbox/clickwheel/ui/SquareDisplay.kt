package com.programmersbox.clickwheel.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmersbox.clickwheel.IpodState
import com.programmersbox.clickwheel.nav.Route
import com.programmersbox.clickwheel.nav.Row
import com.programmersbox.clickwheel.nav.usesTallRows
import com.programmersbox.clickwheel.wheel.Feedback
import kotlinx.coroutines.launch

/** The square player has no wheel, so everything on it is touched directly. [insets] are covered by the device. */
@Composable
fun SquareDisplay(state: IpodState, feedback: Feedback, insets: PaddingValues) {
  if (!state.vm.hasPermission) {
    Box(Modifier.clickable(onClick = state::select)) {
      Message("Clickwheel needs your music", "Tap here and allow access to the audio files on this device.")
    }
    return
  }
  Screens(state) { route ->
    when (route) {
      Route.Main -> Home(state, feedback, insets)
      Route.NowPlaying, Route.Other -> SquarePlaying(state, route, feedback, insets)
      is Route.Deal -> DealScreen(route.songId, state.vm.library) { state.finishDeal(route.songId) }
      else -> SquareList(route, state, insets)
    }
  }
}

/** A Home button. [row] is its place in the main menu, for the arrow keys. */
private class Tile(val label: String, val glyph: String, val color: Long, val row: Int = -1, val route: Route? = null)

private val Pages = listOf(
  listOf(
    Tile("Playing", Glyphs.play, 0xFFD9603B, row = 3),
    Tile("Music", Glyphs.note, 0xFF3F86C9, row = 0),
    Tile("Shuffle", Glyphs.shuffle, 0xFF5D9A3C, row = 1),
    Tile("Settings", Glyphs.gear, 0xFF6C747E, row = 2),
  ),
  listOf(
    Tile("Artists", Glyphs.person, 0xFFC94F7C, route = Route.Artists),
    Tile("Albums", Glyphs.disc, 0xFF2F9C95, route = Route.Albums),
    Tile("Songs", Glyphs.note, 0xFFB9821F, route = Route.Songs),
    Tile("Playlists", Glyphs.list, 0xFF8A62B8, route = Route.Playlists),
  ),
)

private val OtherPage = listOf(Tile(Route.Other.title, Glyphs.loud, 0xFF4B5563, row = 4))

@Composable
private fun Home(state: IpodState, feedback: Feedback, insets: PaddingValues) {
  val tiles = remember { if (state.otherApp == null) Pages else Pages + listOf(OtherPage) }
  val pages = rememberPagerState { tiles.size }
  val scope = rememberCoroutineScope()
  // The arrow keys only move over the rows of the main menu.
  val pointed = if (state.pointing) state.selected(Route.Main) else -1
  LaunchedEffect(pointed) {
    if (pointed >= 0) pages.animateScrollToPage(tiles.indexOfFirst { page -> page.any { it.row == pointed } }.coerceAtLeast(0))
  }
  Column(Modifier.fillMaxSize().background(HomeBackground).padding(insets), horizontalAlignment = Alignment.CenterHorizontally) {
    HorizontalPager(pages, Modifier.weight(1f)) { page ->
      Column(Modifier.fillMaxSize().padding(horizontal = 14.dp).padding(top = 10.dp)) {
        for (pair in tiles[page].chunked(2)) Row(Modifier.weight(1f)) {
          for (tile in pair) HomeTile(tile, state.pointing && state.selected(Route.Main) == tile.row, Modifier.weight(1f)) {
            feedback.press()
            if (tile.route != null) state.go(tile.route) else state.tap(tile.row)
          }
        }
      }
    }
    Row {
      repeat(tiles.size) { page ->
        Box(
          Modifier.size(26.dp)
            .clickable(null, null, role = Role.Button) { scope.launch { pages.animateScrollToPage(page) } }
            .semantics { contentDescription = "Page ${page + 1}" },
          Alignment.Center,
        ) { Box(Modifier.size(7.dp).background(Color.White.copy(alpha = if (pages.currentPage == page) 1f else 0.35f), CircleShape)) }
      }
    }
  }
}

private val HomeBackground = Color(0xFF0C0E11)
private val TileShape = RoundedCornerShape(18.dp)

@Composable
private fun HomeTile(tile: Tile, pointed: Boolean, modifier: Modifier, onTap: () -> Unit) {
  val touch = remember { MutableInteractionSource() }
  val pressed by touch.collectIsPressedAsState()
  Column(
    modifier.fillMaxSize().clickable(touch, null, role = Role.Button, onClick = onTap),
    Arrangement.spacedBy(6.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
  ) {
    Box(
      Modifier.size(76.dp)
        .graphicsLayer { alpha = if (pressed) 0.6f else 1f }
        .background(Color(tile.color), TileShape)
        .background(Brush.verticalGradient(0f to Color(0x30FFFFFF), 0.6f to Color.Transparent), TileShape)
        .then(if (pointed) Modifier.border(3.dp, Color.White, TileShape) else Modifier),
      Alignment.Center,
    ) { Glyph(tile.glyph, Color.White, Modifier.size(40.dp)) }
    Label(tile.label, 14.sp, Color.White)
  }
}

@Composable
private fun SquareList(route: Route, state: IpodState, insets: PaddingValues) {
  val vm = state.vm
  val rows = remember(route, vm.library, vm.settings, state.otherApp, state.update) { state.rows(route) }
  Column(Modifier.fillMaxSize().background(LocalPalette.current.screen)) {
    SquareHeader(route, state, insets)
    when {
      rows.isEmpty() -> Box(Modifier.clickable(onClick = vm::refresh)) { EmptyMessage(route, state, "Hold any song to add it here.") }
      route == Route.CoverFlow -> Box(
        Modifier.fillMaxSize().padding(bottom = insets.calculateBottomPadding()).pointerInput(state) {
          var pending = 0f
          detectHorizontalDragGestures(onDragStart = { pending = 0f }) { change, moved ->
            change.consume()
            pending -= moved / 44.dp.toPx()
            val steps = pending.toInt()
            pending -= steps
            if (steps != 0) state.scroll(steps, 0f)
          }
        },
      ) { CoverFlow(rows, state.selected(route), state::tap) }
      else -> Rows(route, rows, state, insets)
    }
  }
}

@Composable
private fun Rows(route: Route, rows: List<Row>, state: IpodState, insets: PaddingValues) {
  val selected = state.selected(route)
  val list = rememberLazyListState((selected - 2).coerceAtLeast(0))
  LaunchedEffect(selected, state.pointing) {
    if (!state.pointing) return@LaunchedEffect
    val seen = list.layoutInfo.visibleItemsInfo
    val whole = seen.filter { it.offset >= 0 && it.offset + it.size <= list.layoutInfo.viewportEndOffset }.map { it.index }
    if (whole.isEmpty()) return@LaunchedEffect
    if (selected < whole.first()) list.scrollToItem(selected)
    else if (selected > whole.last()) list.scrollToItem((selected - whole.size + 1).coerceAtLeast(0))
  }
  val blink = remember { Animatable(1f) }
  val firstFlash = remember { state.flash }
  LaunchedEffect(state.flash) {
    if (state.flash != firstFlash) blink.animateTo(1f, keyframes {
      durationMillis = 480
      0.2f at 80; 1f at 160; 0.2f at 240; 1f at 320; 0.2f at 400
    })
  }
  val palette = LocalPalette.current
  val now = state.vm.player.now
  LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(bottom = insets.calculateBottomPadding())) {
    itemsIndexed(rows) { i, row ->
      val touch = remember { MutableInteractionSource() }
      val pressed by touch.collectIsPressedAsState()
      val lit = pressed || state.pointing && i == selected
      RowItem(
        row, lit, 46.dp, route.usesTallRows(), now.songId, now.isPlaying, state.vm.settings?.theme, scrollbar = false,
        Modifier
          .graphicsLayer { if (i == selected) alpha = blink.value }
          .drawBehind {
            if (lit) drawRect(Brush.verticalGradient(palette.selection.toList()))
            else drawLine(palette.scrollEdge, Offset(0f, size.height), Offset(size.width, size.height), 0.5.dp.toPx())
          }
          .combinedClickable(
            touch, null,
            onLongClickLabel = if (row.song != null) "Add to On-The-Go" else null,
            onLongClick = if (row.song != null) ({ state.hold(i) }) else null,
          ) { state.tap(i) },
        text = 15.sp,
      )
    }
  }
}

@Composable
private fun SquareHeader(route: Route, state: IpodState, insets: PaddingValues) {
  Row(
    Modifier.fillMaxWidth()
      .background(Brush.verticalGradient(LocalPalette.current.header.toList()))
      .padding(top = insets.calculateTopPadding()).height(44.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    TouchKey("Back", state::back, Modifier.size(44.dp)) { Glyph(Glyphs.chevron, Ink, Modifier.size(18.dp).graphicsLayer { scaleX = -1f }) }
    if (route is Route.AlbumSongs) {
      Cover(route.albumId, Modifier.sharedCover(route.albumId).size(34.dp))
      Column(Modifier.weight(1f).padding(start = 9.dp)) {
        Label(route.title, 14.sp)
        Label(state.vm.library?.album(route.albumId)?.artist.orEmpty(), 12.sp, InkSoft, weight = FontWeight.Normal)
      }
    } else {
      Label(route.title, 16.sp, modifier = Modifier.weight(1f), align = TextAlign.Center)
    }
    val now = state.vm.player.now
    if (now.songId != null) {
      TouchKey("Now Playing", { state.go(Route.NowPlaying) }, Modifier.size(44.dp)) { Equalizer(Ink, now.isPlaying) }
    } else {
      Box(Modifier.size(44.dp))
    }
  }
}

@Composable
internal fun TouchKey(label: String, onTap: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
  val touch = remember { MutableInteractionSource() }
  val pressed by touch.collectIsPressedAsState()
  Box(
    modifier
      .graphicsLayer { alpha = if (pressed) 0.5f else 1f }
      .clickable(touch, null, role = Role.Button, onClick = onTap)
      .semantics { contentDescription = label },
    Alignment.Center,
  ) { content() }
}
