package com.programmersbox.clickwheel.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import com.programmersbox.clickwheel.IpodState
import com.programmersbox.clickwheel.model.Style
import com.programmersbox.clickwheel.nav.Route
import com.programmersbox.clickwheel.nav.isSplitMenu
import com.programmersbox.clickwheel.nav.previewAlbum
import com.programmersbox.clickwheel.nav.usesTallRows

val DisplayWidth = 290.dp
val DisplayHeight = 232.dp
private const val IsDeal = "isDeal"

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Display(state: IpodState, modifier: Modifier = Modifier) {
  Column(
    modifier
      .size(DisplayWidth + 10.dp, DisplayHeight + 10.dp)
      .background(LocalPalette.current.bezel, RoundedCornerShape(12.dp))
      .padding(5.dp)
      .clip(RoundedCornerShape(7.dp))
      .background(LocalPalette.current.screen),
  ) {
    Header(state)
    if (!state.vm.hasPermission) {
      Message("Clickwheel needs your music", "Press the middle button and allow access to the audio files on this phone.")
      return@Column
    }
    SharedTransitionLayout(Modifier.fillMaxSize().clipToBounds()) {
      CompositionLocalProvider(LocalSharedScope provides this, LocalArt provides state.vm.art) {
        NavDisplay(
          backStack = state.stack,
          onBack = state::back,
          sharedTransitionScope = this,
          transitionSpec = { if (leavesDeal(initialState)) fade() else slide(1) },
          popTransitionSpec = { slide(-1) },
          predictivePopTransitionSpec = { slide(-1) },
          entryProvider = { key: NavKey -> NavEntry(key, metadata = mapOf(IsDeal to (key is Route.Deal))) { Screen(key as Route, state) } },
        )
      }
    }
  }
}

private fun slide(direction: Int): ContentTransform {
  val spec = tween<androidx.compose.ui.unit.IntOffset>(SlideMs, easing = FastOutSlowInEasing)
  return slideInHorizontally(spec) { it * direction } togetherWith slideOutHorizontally(spec) { -it * direction }
}

private fun fade(): ContentTransform = fadeIn(tween(SlideMs)) togetherWith fadeOut(tween(SlideMs))

/** The dealt cards are replaced by Now Playing, so only the chosen cover should appear to move. */
private fun leavesDeal(scene: Scene<NavKey>) =
  scene.entries.lastOrNull()?.metadata?.get(IsDeal) == true

@Composable
private fun Screen(route: Route, state: IpodState) {
  val vm = state.vm
  when (route) {
    Route.NowPlaying -> NowPlayingScreen(state)
    is Route.Deal -> DealScreen(route.songId, vm.library) { state.finishDeal(route.songId) }
    else -> {
      val rows = remember(route, vm.library, vm.settings) { state.rows(route) }
      Column(Modifier.fillMaxSize().background(LocalPalette.current.screen)) {
        if (route is Route.AlbumSongs) AlbumHeader(route, state)
        when {
          rows.isNotEmpty() && route == Route.CoverFlow -> CoverFlow(rows, state.selected(route), state::tap)
          rows.isNotEmpty() -> Row(Modifier.fillMaxSize()) {
            val selected = state.selected(route)
            RowList(
              rows, selected, route.usesTallRows(), vm.player.now.songId, vm.player.now.isPlaying,
              vm.settings?.theme, state.flash, state::tap, Modifier.weight(1f),
            )
            if (vm.settings?.style == Style.Classic && route.isSplitMenu()) {
              val album = vm.library?.let { previewAlbum(route, selected, rows.getOrNull(selected), it, vm.player.now.songId) }
              MenuPreview(album, Modifier.weight(1f))
            }
          }
          vm.library == null -> Message("Looking for music", "This takes a moment the first time.")
          route == Route.OnTheGo -> Message("No songs yet", "Hold the middle button on any song to add it here.")
          else -> Message("No music found", "Copy audio files to this phone, then press the middle button to look again.")
        }
      }
    }
  }
}

@Composable
private fun AlbumHeader(route: Route.AlbumSongs, state: IpodState) {
  Row(
    Modifier.fillMaxWidth().background(LocalPalette.current.albumHeader).padding(8.dp, 4.dp),
    Arrangement.spacedBy(9.dp), Alignment.CenterVertically,
  ) {
    Cover(route.albumId, Modifier.sharedCover(route.albumId).size(42.dp))
    Column {
      Label(route.title, 14.sp)
      Label(state.vm.library?.album(route.albumId)?.artist.orEmpty(), 12.sp, InkSoft, weight = FontWeight.Normal)
    }
  }
}

@Composable
private fun Header(state: IpodState) {
  Box(
    Modifier.fillMaxWidth().height(26.dp)
      .background(Brush.verticalGradient(LocalPalette.current.header.toList())),
  ) {
    var depth by remember { mutableIntStateOf(state.stack.size) }
    AnimatedContent(
      state.top, Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 42.dp),
      transitionSpec = {
        val direction = if (state.stack.size >= depth) 1 else -1
        depth = state.stack.size
        (slideInHorizontally(tween(SlideMs)) { it / 3 * direction } + fadeIn(tween(SlideMs))) togetherWith
          (slideOutHorizontally(tween(SlideMs)) { -it / 3 * direction } + fadeOut(tween(SlideMs / 2)))
      },
      label = "title",
    ) { Label(it.title, 14.sp, modifier = Modifier.fillMaxWidth(), align = TextAlign.Center) }
    val now = state.vm.player.now
    if (now.songId != null) {
      Glyph(if (now.isPlaying) Glyphs.play else Glyphs.pause, Ink, Modifier.align(Alignment.CenterStart).padding(start = 8.dp).size(13.dp))
    }
    Battery(Modifier.align(Alignment.CenterEnd).padding(end = 8.dp))
  }
}

/** Shows a bolt beside it while plugged in, and turns red when low. */
@Composable
private fun Battery(modifier: Modifier) {
  var level by remember { mutableFloatStateOf(1f) }
  var plugged by remember { mutableStateOf(false) }
  val context = LocalContext.current
  val ink = Ink
  DisposableEffect(context) {
    val receiver = object : BroadcastReceiver() {
      override fun onReceive(context: Context, intent: Intent) {
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, scale) / scale.toFloat()
        plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
      }
    }
    context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    onDispose { context.unregisterReceiver(receiver) }
  }
  val low = level <= 0.15f && !plugged
  val outline = if (low) BatteryRed else ink
  Canvas(modifier.size(22.dp, 10.dp)) {
    val line = 1.2f.dp.toPx()
    val body = size.width - 2.dp.toPx()
    drawRect(outline, Offset(line / 2, line / 2), Size(body - line, size.height - line), style = Stroke(line))
    drawRect(outline, Offset(body, size.height * 0.3f), Size(2.dp.toPx(), size.height * 0.4f))
    val inset = line * 2
    // Keep a sliver visible when nearly empty.
    val fill = ((body - inset * 2) * level).coerceAtLeast(line)
    drawRect(if (low) BatteryRed else BatteryGreen, Offset(inset, inset), Size(fill, size.height - inset * 2))
    if (plugged) {
      val bolt = Path().apply {
        BoltPoints.forEachIndexed { i, (x, y) ->
          val at = Offset((x - 8.6f).dp.toPx(), (y + 0.5f).dp.toPx())
          if (i == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y)
        }
        close()
      }
      drawPath(bolt, ink)
    }
  }
}

private val BatteryRed = Color(0xFFD0342C)
private val BatteryGreen = Color(0xFF4CA64C)
private val BoltPoints = listOf(4.3f to 0f, 0f to 5.2f, 2.7f to 5.2f, 1.9f to 9f, 6.2f to 3.6f, 3.4f to 3.6f)
