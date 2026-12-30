package com.programmersbox.clickwheel.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit

val Ink: Color @Composable get() = LocalPalette.current.ink
val InkSoft: Color @Composable get() = LocalPalette.current.inkSoft

@Composable
fun Label(
  text: String,
  size: TextUnit,
  color: Color = Ink,
  modifier: Modifier = Modifier,
  weight: FontWeight = FontWeight.Bold,
  align: TextAlign = TextAlign.Start,
  maxLines: Int = 1,
) {
  BasicText(
    text, modifier,
    TextStyle(color = color, fontSize = size, fontWeight = weight, textAlign = align, lineHeight = size * 1.25f),
    overflow = TextOverflow.Ellipsis, maxLines = maxLines,
  )
}

/**
 * Keeps what is drawn here as a picture until it changes. Slow graphics chips cannot paint the large gradients of
 * the player again for every frame.
 */
fun Modifier.keepDrawn() = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }

/** Icons as path data in a 24 by 24 box. */
object Glyphs {
  const val previous = "M12 12L21 6v12zM3 12l9-6v12z"
  const val next = "M12 12L3 6v12zM21 12l-9-6v12z"
  const val playPause = "M2 5l10 7-10 7zM14 5h3v14h-3zM19 5h3v14h-3z"
  const val play = "M6 4l14 8-14 8z"
  const val pause = "M6 5h4v14H6zM14 5h4v14h-4z"
  const val chevron = "M8 4l8 8-8 8-2.2-2.2L11.600 12 5.800 6.200z"
  const val note = "M8 5l12-2v13a3.500 2.800 0 1 1-2.200-2.600V7.500L10.200 9v10a3.500 2.800 0 1 1-2.200-2.600z"
  const val check = "M9 19.500L2.500 13l2.300-2.300L9 14.900 19.200 4.700 21.500 7z"
  const val shuffle = "M2 5h5l9 11h2v-3l5 4.500-5 4.500v-3h-4L6 8H2zM2 16h4l2-2.500 2 2.400L7.500 19H2zM12 8l2-3h4V2l5 4.500L18 11V8h-2.500l-1.700 2.300z"
  const val gear = "M10 1h4l.6 3 2.200 1 2.600-1.700 2.800 2.800-1.700 2.600 1 2.200 3 .6v4l-3 .6-1 2.200 1.700 2.600-2.800 2.800-2.600-1.700-2.200 1-.6 3h-4l-.6-3-2.200-1-2.600 1.700-2.800-2.800 1.700-2.600-1-2.200-3-.6v-4l3-.6 1-2.200L2.800 6.100l2.800-2.800L8.200 5l1.200-1zM12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8z"
  const val grid = "M3 3h8v8H3zM13 3h8v8h-8zM3 13h8v8H3zM13 13h8v8h-8z"
  const val person = "M12 3a4.500 4.500 0 1 0 0 9 4.500 4.500 0 0 0 0-9zM3 21c0-4.500 4-7.500 9-7.500s9 3 9 7.500z"
  const val disc = "M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20zM12 9a3 3 0 1 1 0 6 3 3 0 0 1 0-6z"
  const val list = "M3 5h18v2.500H3zM3 11h18v2.500H3zM3 17h11v2.500H3z"
  const val quiet = "M5 9h4l5-5v16l-5-5H5z"
  const val loud = "M2 9h4l5-5v16l-5-5H2zM14 7.500q4.500 4.500 0 9l-1.300-1.300q3.200-3.200 0-6.400zM17 4.500q7.500 7.500 0 15l-1.300-1.300q6.200-6.200 0-12.400z"
}

@Composable
fun Glyph(data: String, color: Color, modifier: Modifier = Modifier) {
  val path = remember(data) { PathParser().parsePathString(data).toPath() }
  Canvas(modifier) {
    scale(size.minDimension / 24f, pivot = androidx.compose.ui.geometry.Offset.Zero) { drawPath(path, color) }
  }
}
