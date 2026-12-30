package com.programmersbox.clickwheel.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmersbox.clickwheel.IpodState
import com.programmersbox.clickwheel.model.Song
import com.programmersbox.clickwheel.nav.Route
import com.programmersbox.clickwheel.wheel.Feedback
import com.programmersbox.clickwheel.wheel.WheelButton

/** From the bottom of the display to the middle of the play button, where the shrinking wheel lands. */
internal val PlayKeyHeight = 32.dp

/** The cover fills the display. Tapping it hides or shows everything else. */
@Composable
internal fun SquarePlaying(state: IpodState, route: Route, feedback: Feedback, insets: PaddingValues) {
  val song = state.playing(route).song
  var controls by rememberSaveable { mutableStateOf(true) }
  Box(Modifier.fillMaxSize().background(LocalPalette.current.screen)) {
    if (song == null) {
      NothingPlaying(route)
    } else {
      AnimatedContent(song, transitionSpec = { skip(state.skipDirection) }, contentKey = { coverKey(route, it) }, label = "cover") {
        Cover(it.albumId, Modifier.sharedCover(it.albumId).fillMaxSize())
      }
      Box(
        Modifier.fillMaxSize().clickable(null, null, onClickLabel = if (controls) "Hide controls" else "Show controls") { controls = !controls },
      )
    }
    AnimatedVisibility(controls || song == null || state.vm.volumeVisible, enter = fadeIn(), exit = fadeOut()) {
      Box(Modifier.fillMaxSize()) {
        TouchKey("Home", state::home, Modifier.padding(insets).padding(8.dp).size(44.dp).background(Color(0x80000000), CircleShape)) {
          Glyph(Glyphs.grid, Color.White, Modifier.size(22.dp))
        }
        state.otherApp?.takeIf { route == Route.Other && song != null }?.let {
          Label(
            it, 12.sp, Color.White,
            Modifier.align(Alignment.TopEnd).padding(insets).padding(14.dp).background(Color(0xA6000000), CircleShape).padding(10.dp, 4.dp),
          )
        }
        if (song != null) Controls(state, route, song, feedback, insets, Modifier.align(Alignment.BottomCenter))
      }
    }
  }
}

@Composable
private fun Controls(state: IpodState, route: Route, song: Song, feedback: Feedback, insets: PaddingValues, modifier: Modifier) {
  val position by rememberPosition(state, route)
  // Where the finger holds the progress bar, until it lets go.
  var held by remember(song.id) { mutableStateOf<Float?>(null) }
  val played = if (song.durationMs > 0) position / song.durationMs.toFloat() else 0f
  Column(
    modifier.fillMaxWidth()
      .background(Brush.verticalGradient(0f to Color.Transparent, 0.45f to Color(0xB8000000), 1f to Color(0xE6000000)))
      .padding(top = 40.dp).padding(insets).padding(horizontal = 16.dp).padding(bottom = PlayKeyHeight - 24.dp),
  ) {
    Label(song.title, 18.sp, Color.White, Modifier.sharedTitle(song.id).basicMarquee())
    val line = held?.let { "${time((it * song.durationMs).toLong())} of ${time(song.durationMs)}" } ?: song.artist
    Label(line, 14.sp, Color(0xE6FFFFFF), weight = FontWeight.Normal)
    if (state.vm.volumeVisible) {
      Row(Modifier.height(28.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Glyph(Glyphs.quiet, Color.White, Modifier.size(16.dp))
        Bar({ state.vm.volume / state.vm.maxVolume.toFloat() }, Modifier.weight(1f))
        Glyph(Glyphs.loud, Color.White, Modifier.size(16.dp))
      }
    } else {
      SeekBar({ held ?: played }, { if (song.durationMs > 0) held = it }) {
        if (song.durationMs > 0) state.seekTo((it * song.durationMs).toLong().coerceAtMost(song.durationMs - 1000).coerceAtLeast(0))
        held = null
      }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
      @Composable fun key(label: String, glyph: String, button: WheelButton) =
        TouchKey(label, { feedback.press(); state.press(button) }, Modifier.size(72.dp, 48.dp)) { Glyph(glyph, Color.White, Modifier.size(36.dp)) }
      key("Previous song", Glyphs.previous, WheelButton.Previous)
      val playing = state.playing(route).isPlaying
      key(if (playing) "Pause" else "Play", if (playing) Glyphs.pause else Glyphs.play, WheelButton.PlayPause)
      key("Next song", Glyphs.next, WheelButton.Next)
    }
  }
}

/** Tap or drag to another place in the song. Its touch area is much taller than the line. */
@Composable
internal fun SeekBar(fraction: () -> Float, onHold: (Float?) -> Unit, color: Color = Color.White, onSeek: (Float) -> Unit) {
  val seek by rememberUpdatedState(onSeek)
  val hold by rememberUpdatedState(onHold)
  val shown = fraction().coerceIn(0f, 1f)
  Bar(
    { shown },
    Modifier.fillMaxWidth()
      .pointerInput(Unit) {
        awaitEachGesture {
          val down = awaitFirstDown()
          down.consume()
          var at = (down.position.x / size.width).coerceIn(0f, 1f)
          hold(at)
          while (true) {
            // The gesture can be taken away, for example by the system's back swipe.
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
            if (change == null || change.isConsumed) return@awaitEachGesture hold(null)
            if (!change.pressed) break
            at = (change.position.x / size.width).coerceIn(0f, 1f)
            hold(at)
            change.consume()
          }
          seek(at)
        }
      }
      .semantics {
        contentDescription = "Position in the song"
        progressBarRangeInfo = ProgressBarRangeInfo(shown, 0f..1f)
        setProgress { seek(it.coerceIn(0f, 1f)); true }
      },
    color,
  )
}

@Composable
private fun Bar(fraction: () -> Float, modifier: Modifier, color: Color = Color.White) {
  Canvas(modifier.height(28.dp)) {
    val thick = 6.dp.toPx()
    val at = Offset(0f, (size.height - thick) / 2)
    val round = CornerRadius(thick / 2)
    drawRoundRect(color.copy(alpha = 0.35f), at, Size(size.width, thick), round)
    drawRoundRect(color, at, Size(size.width * fraction().coerceIn(0f, 1f), thick), round)
  }
}
