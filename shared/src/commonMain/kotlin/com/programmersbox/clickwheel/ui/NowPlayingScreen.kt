package com.programmersbox.clickwheel.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.programmersbox.clickwheel.IpodState
import com.programmersbox.clickwheel.model.Song
import com.programmersbox.clickwheel.model.Style
import com.programmersbox.clickwheel.nav.Route
import kotlinx.coroutines.delay

@Composable
fun NowPlayingScreen(state: IpodState, route: Route) {
  val now = state.playing(route)
  val song = now.song ?: return NothingPlaying(route)
  val direction = state.skipDirection

  val classic = state.vm.settings?.style == Style.Classic
  val palette = LocalPalette.current
  val backdrop = if (classic) Brush.verticalGradient(0.5f to palette.screen, 1f to palette.preview.second) else SolidColor(palette.screen)

  Box(Modifier.fillMaxSize().background(backdrop)) {
    // The cover rests a little smaller while paused and pops up when playing.
    val scale by animateFloatAsState(if (now.isPlaying) 1f else 0.9f, spring(0.45f, 380f), label = "cover")
    AnimatedContent(
      song, Modifier.offset(if (classic) 14.dp else 12.dp, if (classic) 14.dp else 22.dp).graphicsLayer { scaleX = scale; scaleY = scale },
      transitionSpec = { skip(direction) }, contentKey = { coverKey(route, it) }, label = "cover",
    ) { shown ->
      val album = shown.albumId
      if (classic) ReflectedCover(album, 118.dp, coverModifier = Modifier.sharedCover(album), tilt = arrivingTilt(16f))
      else Cover(album, Modifier.sharedCover(album).shadow(3.dp).size(112.dp))
    }

    AnimatedContent(
      song, Modifier.padding(start = if (classic) 144.dp else 136.dp, end = 8.dp, top = 26.dp).fillMaxWidth(),
      transitionSpec = { skip(direction) }, contentKey = Song::id, label = "song",
    ) { shown ->
      Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Label(shown.title, 16.sp, modifier = Modifier.sharedTitle(shown.id).basicMarquee())
        Label(shown.artist, 13.sp, weight = FontWeight.Normal)
        Label(shown.album, 13.sp, weight = FontWeight.Normal)
        now.note?.let { Label(it, 13.sp, InkSoft, weight = FontWeight.Normal) }
      }
    }

    AnimatedContent(
      state.vm.volumeVisible, Modifier.align(Alignment.BottomCenter).padding(12.dp, 10.dp).fillMaxWidth().height(28.dp),
      transitionSpec = {
        val up = if (targetState) 1 else -1
        (slideInVertically(spring(0.6f, 500f)) { it * up } + fadeIn()) togetherWith (slideOutVertically { -it * up } + fadeOut())
      },
      label = "meter",
    ) { volume -> if (volume) VolumeMeter(state) else ProgressMeter(state, route, song) }
  }
}

/** Songs of an album share a cover, which stays in place between them. Another app may send a song's cover late. */
internal fun coverKey(route: Route, song: Song) = if (route == Route.Other) song.id else song.albumId

/** The old song leaves on one side while the new one springs in from the other. */
internal fun <S> AnimatedContentTransitionScope<S>.skip(direction: Int): ContentTransform =
  (slideInHorizontally(spring(0.65f, 320f)) { it * 2 * direction } + fadeIn(tween(120))) togetherWith
    (slideOutHorizontally(tween(260)) { -it * 2 * direction } + fadeOut(tween(220))) using null

@Composable
private fun VolumeMeter(state: IpodState) {
  Row(Modifier.fillMaxSize(), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
    Glyph(Glyphs.quiet, Ink, Modifier.size(16.dp))
    val level by animateFloatAsState(state.vm.volume / state.vm.maxVolume.toFloat(), spring(0.7f, 900f), label = "volume")
    Meter({ level }, Modifier.weight(1f))
    Glyph(Glyphs.loud, Ink, Modifier.size(16.dp))
  }
}

@Composable
internal fun rememberPosition(state: IpodState, route: Route): LongState {
  val position = remember { mutableLongStateOf(state.positionMs(route)) }
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  LaunchedEffect(lifecycle) {
    lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
      while (true) {
        position.longValue = state.positionMs(route)
        delay(200)
      }
    }
  }
  return position
}

@Composable
private fun ProgressMeter(state: IpodState, route: Route, song: Song) {
  val position by rememberPosition(state, route)
  val shown = position.coerceIn(0, song.durationMs)
  Row(Modifier.fillMaxSize(), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
    Label(time(shown), 11.sp, modifier = Modifier.width(36.dp))
    Meter({ if (song.durationMs > 0) shown / song.durationMs.toFloat() else 0f }, Modifier.weight(1f), state.seeking)
    Label("-" + time(song.durationMs - shown), 11.sp, modifier = Modifier.width(40.dp), align = TextAlign.End)
  }
}

@Composable
private fun Meter(fraction: () -> Float, modifier: Modifier, handle: Boolean = false) {
  val pulse = if (handle) {
    rememberInfiniteTransition(label = "handle")
      .animateFloat(0.85f, 1.15f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "handle")
  } else null
  val palette = LocalPalette.current
  Canvas(modifier.height(12.dp)) {
    drawRect(Brush.verticalGradient(palette.meter.toList()))
    val x = size.width * fraction().coerceIn(0f, 1f)
    drawRect(Brush.verticalGradient(listOf(Color(0xFF8CC6F5), Color(0xFF2F7BD0))), size = Size(x, size.height))
    drawRect(palette.meterEdge, style = Stroke(1.dp.toPx()))
    if (pulse != null) {
      val side = 11.dp.toPx() * pulse.value
      rotate(45f, Offset(x, size.height / 2)) {
        drawRect(palette.ink, Offset(x - side / 2, (size.height - side) / 2), Size(side, side))
      }
    }
  }
}

fun time(ms: Long): String {
  val seconds = ms / 1000
  val hours = seconds / 3600
  fun two(n: Long) = n.toString().padStart(2, '0')
  return if (hours > 0) "$hours:${two(seconds / 60 % 60)}:${two(seconds % 60)}"
  else "${seconds / 60}:${two(seconds % 60)}"
}

@Composable
internal fun NothingPlaying(route: Route) =
  Message("Nothing is playing", if (route == Route.Other) "Start something in any app and it shows up here." else "Choose a song from Music.")

@Composable
fun Message(title: String, detail: String) {
  Column(
    Modifier.fillMaxSize().background(LocalPalette.current.screen).padding(20.dp),
    Arrangement.spacedBy(6.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
  ) {
    Label(title, 16.sp, align = TextAlign.Center, maxLines = 2)
    Label(detail, 13.sp, InkSoft, weight = FontWeight.Normal, align = TextAlign.Center, maxLines = 5)
  }
}
