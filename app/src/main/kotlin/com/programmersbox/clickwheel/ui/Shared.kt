package com.programmersbox.clickwheel.ui

import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SharedTransitionScope.ResizeMode.Companion.scaleToBounds
import androidx.compose.animation.core.ArcMode
import androidx.compose.animation.core.ExperimentalAnimationSpecApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import com.programmersbox.clickwheel.data.ArtCache

const val SlideMs = 420

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedScope = staticCompositionLocalOf<SharedTransitionScope> { error("Used outside the display") }
val LocalArt = staticCompositionLocalOf<ArtCache> { error("Used outside the display") }

/** Covers and titles swing along a slight arc instead of a straight line. */
@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalAnimationSpecApi::class)
private val Arc = BoundsTransform { initial, _ ->
  keyframes {
    durationMillis = SlideMs
    initial at 0 using ArcMode.ArcAbove using FastOutSlowInEasing
  }
}

/** Makes this cover fly to and from the same album's cover on the next screen. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedCover(albumId: Long): Modifier = with(LocalSharedScope.current) {
  this@sharedCover.sharedElement(
    rememberSharedContentState("cover-$albumId"), LocalNavAnimatedContentScope.current, boundsTransform = Arc,
  )
}

/** Makes this title fly to and from the same song's title on the next screen. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedTitle(songId: Long): Modifier = with(LocalSharedScope.current) {
  this@sharedTitle.sharedBounds(
    rememberSharedContentState("title-$songId"), LocalNavAnimatedContentScope.current,
    // Swap to the new text quickly, so the title stays solid while it flies.
    enter = fadeIn(tween(80)), exit = fadeOut(tween(80)),
    boundsTransform = Arc, resizeMode = scaleToBounds(ContentScale.FillHeight, Alignment.CenterStart),
  )
}

private val Placeholders = listOf(
  0xFF3F7CAC to 0xFF1F3B57, 0xFFE2694A to 0xFF8A2F2A, 0xFF4FA38A to 0xFF1D5148,
  0xFFB06AB3 to 0xFF4A2A6A, 0xFFE0A030 to 0xFF9A5B1A, 0xFF7A8794 to 0xFF3B444E,
)

/** An album cover, or a colored card with a note when the album has none. */
@Composable
fun Cover(albumId: Long, modifier: Modifier = Modifier) {
  val art = LocalArt.current
  var image by remember(albumId) { mutableStateOf(art.cached(albumId)) }
  LaunchedEffect(albumId) { if (image == null) image = art.load(albumId) }
  Box(modifier, Alignment.Center) {
    val loaded = image
    if (loaded != null) {
      Image(loaded, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    } else {
      val (top, bottom) = Placeholders[Math.floorMod(albumId, Placeholders.size.toLong()).toInt()]
      Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(top), Color(bottom)))), Alignment.Center) {
        Glyph(Glyphs.note, Color.White.copy(alpha = 0.85f), Modifier.fillMaxSize(0.5f))
      }
    }
  }
}
