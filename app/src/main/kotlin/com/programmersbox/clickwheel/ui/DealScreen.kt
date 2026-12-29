package com.programmersbox.clickwheel.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.programmersbox.clickwheel.model.Library

private const val DealtCards = 6
private const val GapMs = 95
private const val FlightMs = 320

/** Deals random covers onto a pile. The last card is the chosen song, and flies on to Now Playing. */
@Composable
fun DealScreen(songId: Long, library: Library?, onDone: () -> Unit) {
  val song = library?.song(songId)
  if (library == null) return
  if (song == null) {
    LaunchedEffect(Unit) { onDone() }
    return
  }
  val cards = remember {
    val others = library.albums.map { it.id }.filter { it != song.albumId }.shuffled().take(DealtCards)
    others + song.albumId
  }
  val total = GapMs * cards.lastIndex + FlightMs
  val clock = remember { Animatable(0f) }
  LaunchedEffect(Unit) {
    clock.animateTo(total.toFloat(), tween(total + 90, easing = LinearEasing))
    onDone()
  }
  Box(Modifier.fillMaxSize().background(LocalPalette.current.screen), Alignment.Center) {
    cards.forEachIndexed { i, albumId ->
      val side = if (i % 2 == 0) -1 else 1
      val isLast = i == cards.lastIndex
      Cover(
        albumId,
        Modifier
          .graphicsLayer {
            val t = overshoot(((clock.value - i * GapMs) / FlightMs).coerceIn(0f, 1f))
            translationX = (1 - t) * side * 260.dp.toPx()
            translationY = (1 - t) * (-60 + i * 20).dp.toPx()
            val rest = if (isLast) 0f else side * (5f + i * 2f)
            rotationZ = rest + (1 - t) * side * 80f
          }
          .then(if (isLast) Modifier.sharedCover(albumId) else Modifier)
          .shadow(4.dp)
          .size(120.dp),
      )
    }
  }
}

/** Eases out slightly past 1 and settles back, like a card landing. */
private fun overshoot(t: Float): Float {
  val s = 1.4f
  val u = t - 1
  return u * u * ((s + 1) * u + s) + 1
}
