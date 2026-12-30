package com.programmersbox.clickwheel.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmersbox.clickwheel.model.ThemeColor
import com.programmersbox.clickwheel.nav.Action
import com.programmersbox.clickwheel.nav.Row
import com.programmersbox.clickwheel.nav.scrollOffset
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * A list moved by the wheel. Only the rows in view are composed, so thousands of songs stay smooth.
 *
 * @param flash changes each time the selected row should blink.
 */
@Composable
fun RowList(
  rows: List<Row>,
  selected: Int,
  tall: Boolean,
  playingId: Long?,
  isPlaying: Boolean,
  theme: ThemeColor?,
  flash: Int,
  onTap: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
    val density = LocalDensity.current
    val palette = LocalPalette.current
    val wanted = (if (tall) 41.dp else 25.dp) * density.fontScale
    val visible = (maxHeight / wanted).toInt().coerceAtLeast(1)
    // Stretch rows a hair so a whole number of them fills the screen.
    val rowHeight = if (rows.size > visible) maxHeight / visible else wanted
    val rowPx = with(density) { rowHeight.toPx() }

    val saved = rememberSaveable { mutableIntStateOf(0) }
    val offset = scrollOffset(saved.intValue, selected, visible, rows.size)
    LaunchedEffect(offset) { saved.intValue = offset }
    val scroll = animateFloatAsState(offset.toFloat(), tween(130), label = "scroll")
    val bar = animateFloatAsState(selected.toFloat(), spring(0.62f, 1100f), label = "bar")
    val first by remember { derivedStateOf { floor(scroll.value).toInt() } }

    val blink = remember { Animatable(1f) }
    val firstFlash = remember { flash }
    LaunchedEffect(flash) {
      if (flash != firstFlash) blink.animateTo(1f, keyframes {
        durationMillis = 480
        0f at 80; 1f at 160; 0f at 240; 1f at 320; 0f at 400
      })
    }

    Box(
      Modifier.fillMaxWidth().height(rowHeight)
        .offset { IntOffset(0, ((bar.value - scroll.value) * rowPx).roundToInt()) }
        .graphicsLayer { alpha = blink.value }
        .background(Brush.verticalGradient(palette.selection.toList())),
    )
    val scrollbar = rows.size > visible
    for (i in first.coerceAtLeast(0)..(first + visible).coerceAtMost(rows.lastIndex)) key(i) {
      RowItem(
        rows[i], i == selected, rowHeight, tall, playingId, isPlaying, theme, scrollbar,
        Modifier
          .offset { IntOffset(0, ((i - scroll.value) * rowPx).roundToInt()) }
          .clickable(interactionSource = null, indication = null) { onTap(i) },
      )
    }
    if (scrollbar) Canvas(Modifier.align(Alignment.TopEnd).width(8.dp).fillMaxHeight().background(palette.screen)) {
      drawRect(palette.scrollEdge, size = Size(1.dp.toPx(), size.height))
      val thumb = (size.height * visible / rows.size).coerceAtLeast(14.dp.toPx())
      val travel = (size.height - thumb) * scroll.value / (rows.size - visible)
      drawRect(
        Brush.horizontalGradient(listOf(Color(0xFF8CC2F2), Color(0xFF3B82D3))),
        Offset(1.dp.toPx(), travel), Size(size.width - 1.dp.toPx(), thumb),
      )
    }
  }
}

@Composable
internal fun RowItem(
  row: Row,
  isSelected: Boolean,
  height: Dp,
  tall: Boolean,
  playingId: Long?,
  isPlaying: Boolean,
  theme: ThemeColor?,
  scrollbar: Boolean,
  modifier: Modifier,
  text: TextUnit = 14.sp,
) {
  val color = if (isSelected) Color.White else Ink
  Row(
    modifier.fillMaxWidth().height(height)
      .semantics(mergeDescendants = true) { selected = isSelected }
      .padding(start = if (row.albumId != null) 4.dp else 8.dp, end = if (scrollbar) 14.dp else 8.dp),
    Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
  ) {
    row.albumId?.let { Cover(it, Modifier.sharedCover(it).size(35.dp)) }
    (row.action as? Action.PickTheme)?.let {
      Box(Modifier.size(15.dp).background(Color.White).padding(1.dp).background(it.theme.color(LocalDark.current)))
    }
    Column(Modifier.weight(1f)) {
      val song = row.song
      Label(row.label, text, color, if (song != null) Modifier.sharedTitle(song.id) else Modifier)
      if (tall && row.sub != null) Label(row.sub, 11.sp, if (isSelected) color else InkSoft, weight = FontWeight.Normal)
    }
    val action = row.action
    when {
      row.song != null && row.song?.id == playingId -> Equalizer(color, isPlaying)
      action is Action.PickTheme -> if (action.theme == theme) Glyph(Glyphs.check, color, Modifier.size(12.dp))
      row.value != null -> Label(row.value, 13.sp, if (isSelected) color else InkSoft, weight = FontWeight.Normal, align = TextAlign.End)
      action is Action.Go -> Glyph(Glyphs.chevron, color, Modifier.size(12.dp))
    }
  }
}

/** Three bouncing bars beside the current song. They rest while paused. */
@Composable
fun Equalizer(color: Color, isPlaying: Boolean, modifier: Modifier = Modifier) {
  if (!isPlaying) {
    Canvas(modifier.size(13.dp, 11.dp)) { drawBars(color, listOf(0.3f, 0.3f, 0.3f)) }
    return
  }
  val clock = rememberInfiniteTransition(label = "equalizer")
  val bars = listOf(430, 610, 520).map {
    clock.animateFloat(0.2f, 1f, infiniteRepeatable(tween(it, easing = LinearEasing), RepeatMode.Reverse), label = "bar")
  }
  Canvas(modifier.size(13.dp, 11.dp)) { drawBars(color, bars.map { it.value }) }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBars(color: Color, heights: List<Float>) {
  heights.forEachIndexed { i, h ->
    drawRect(color, Offset(i * 5.dp.toPx(), size.height * (1 - h)), Size(3.dp.toPx(), size.height * h))
  }
}
