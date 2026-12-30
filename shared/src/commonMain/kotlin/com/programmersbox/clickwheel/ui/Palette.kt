package com.programmersbox.clickwheel.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.programmersbox.clickwheel.model.ThemeColor

/** Every color that differs between light and dark, apart from the body itself. Pairs are top to bottom. */
@Immutable
data class Palette(
  val ink: Color,
  val inkSoft: Color,
  val screen: Color,
  val bezel: Color,
  val header: Pair<Color, Color>,
  val albumHeader: Color,
  val selection: Pair<Color, Color>,
  val scrollEdge: Color,
  val meter: Pair<Color, Color>,
  val meterEdge: Color,
  val wheel: Pair<Color, Color>,
  val wheelLabel: Color,
  val wheelEdge: Color,
  val center: Pair<Color, Color>,
  val centerEdge: Color,
  /** Light bands across the metal: left edge, shadow, right edge. */
  val sheen: Triple<Color, Color, Color>,
  /** Behind the cover in split menus and on the Classic Now Playing screen. */
  val preview: Pair<Color, Color>,
)

private val Light = Palette(
  ink = Color(0xFF15181C),
  inkSoft = Color(0xFF50565E),
  screen = Color.White,
  bezel = Color(0xFF101214),
  header = Color.White to Color(0xFFD4D9DE),
  albumHeader = Color(0xFFE9ECEF),
  selection = Color(0xFF4E9AE0) to Color(0xFF2468BE),
  scrollEdge = Color(0x40000000),
  meter = Color(0xFFD5D8DC) to Color.White,
  meterEdge = Color(0xFF8B9199),
  wheel = Color(0xFFFDFDFD) to Color(0xFFE9EBED),
  wheelLabel = Color(0xFF6A727A),
  wheelEdge = Color(0x14000000),
  center = Color(0x1A000000) to Color(0x38FFFFFF),
  centerEdge = Color(0x24000000),
  sheen = Triple(Color(0x47FFFFFF), Color(0x14000000), Color(0x33FFFFFF)),
  preview = Color(0xFFFDFDFD) to Color(0xFFCFD4DA),
)

private val Dark = Palette(
  ink = Color(0xFFEEF0F3),
  inkSoft = Color(0xFFB4BAC2),
  screen = Color(0xFF101316),
  bezel = Color.Black,
  header = Color(0xFF3C4148) to Color(0xFF24282D),
  albumHeader = Color(0xFF1F2328),
  selection = Color(0xFF3B86CF) to Color(0xFF1F5DA6),
  scrollEdge = Color(0x2EFFFFFF),
  meter = Color(0xFF08090B) to Color(0xFF2A2F35),
  meterEdge = Color(0xFF59616B),
  wheel = Color(0xFF30343A) to Color(0xFF202327),
  wheelLabel = Color(0xFFBCC4CD),
  wheelEdge = Color(0x14FFFFFF),
  center = Color(0x0DFFFFFF) to Color(0x29FFFFFF),
  centerEdge = Color(0x24FFFFFF),
  sheen = Triple(Color(0x21FFFFFF), Color(0x2E000000), Color(0x12FFFFFF)),
  preview = Color(0xFF23272C) to Color(0xFF0B0D0F),
)

val LocalPalette = compositionLocalOf { Light }
val LocalDark = compositionLocalOf { false }

fun ThemeColor.color(dark: Boolean) = Color(if (dark) darkArgb else argb)

/** A dark body needs light icons on it, whichever mode the display is in. */
fun ThemeColor.isDarkBody(dark: Boolean) = dark || this == ThemeColor.Black

/** Black keeps its black wheel in light mode, while the display stays light. */
private fun target(theme: ThemeColor, dark: Boolean): Palette = when {
  dark -> Dark
  theme == ThemeColor.Black -> Light.copy(
    wheel = Color(0xFF1B1D20) to Color(0xFF0D0E10),
    wheelLabel = Color(0xFFECEEF0),
    wheelEdge = Dark.wheelEdge,
    center = Dark.center,
    centerEdge = Dark.centerEdge,
    sheen = Dark.sheen,
  )
  else -> Light
}

/** The colors for this theme and mode, fading over when either changes. */
@Composable
fun animatedPalette(theme: ThemeColor, dark: Boolean): Palette {
  val goal = remember(theme, dark) { target(theme, dark) }
  var from by remember { mutableStateOf(goal) }
  var to by remember { mutableStateOf(goal) }
  val progress = remember { Animatable(1f) }
  val shown = if (progress.value == 1f) to else mix(from, to, progress.value)
  LaunchedEffect(goal) {
    if (goal == to) return@LaunchedEffect
    from = if (progress.value == 1f) to else mix(from, to, progress.value)
    progress.snapTo(0f)
    to = goal
    progress.animateTo(1f, tween(400))
  }
  return shown
}

private fun mix(a: Palette, b: Palette, t: Float): Palette {
  fun of(x: Color, y: Color) = lerp(x, y, t)
  fun of(x: Pair<Color, Color>, y: Pair<Color, Color>) = of(x.first, y.first) to of(x.second, y.second)
  return Palette(
    of(a.ink, b.ink), of(a.inkSoft, b.inkSoft), of(a.screen, b.screen), of(a.bezel, b.bezel),
    of(a.header, b.header), of(a.albumHeader, b.albumHeader), of(a.selection, b.selection),
    of(a.scrollEdge, b.scrollEdge), of(a.meter, b.meter), of(a.meterEdge, b.meterEdge),
    of(a.wheel, b.wheel), of(a.wheelLabel, b.wheelLabel), of(a.wheelEdge, b.wheelEdge),
    of(a.center, b.center), of(a.centerEdge, b.centerEdge),
    Triple(of(a.sheen.first, b.sheen.first), of(a.sheen.second, b.sheen.second), of(a.sheen.third, b.sheen.third)),
    of(a.preview, b.preview),
  )
}
