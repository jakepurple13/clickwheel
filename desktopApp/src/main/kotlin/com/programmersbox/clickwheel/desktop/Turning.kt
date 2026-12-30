package com.programmersbox.clickwheel.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.programmersbox.clickwheel.ui.PlayerShape
import com.programmersbox.clickwheel.ui.Power
import com.programmersbox.clickwheel.ui.SquarePlayer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private fun Density.corner(shape: PlayerShape) = lerp(34.dp, 40.dp, shape.squareness).toPx()

/** The height of the player now, out of its [tall] one. */
private fun Density.height(shape: PlayerShape, tall: Float) = tall + (SquarePlayer.height.toPx() - tall) * shape.squareness

/** Cuts the player to its shape, turns it around its upright middle, and fades it as it starts or stops. */
fun Modifier.turning(shape: PlayerShape, power: Power) = graphicsLayer {
  val player = Size(size.width, height(shape, size.height))
  val corner = CornerRadius(corner(shape))
  clip = true
  alpha = power.see
  this.shape = GenericShape { _, _ -> addRoundRect(RoundRect(0f, 0f, player.width, player.height, corner)) }
  rotationY = shape.angle
  cameraDistance = 26f * density
  transformOrigin = TransformOrigin(0.5f, player.height / 2 / size.height)
  // The near edge looks bigger while turning. Move back a little, so it stays inside the window.
  scaleX = (1 - 0.1f * abs(sin(shape.angle * PI.toFloat() / 180))) * power.size
  scaleY = scaleX
}

/** Light catches the top edge of the metal. */
fun Modifier.edgeLight(shape: PlayerShape, darkBody: Boolean) = drawWithContent {
  drawContent()
  val line = 1.dp.toPx()
  val height = height(shape, size.height)
  val light = Brush.verticalGradient(listOf(Color(if (darkBody) 0x40FFFFFF else 0x80FFFFFF), Color(0x26000000)), 0f, height)
  drawRoundRect(light, Offset(line / 2, line / 2), Size(size.width - line, height - line), CornerRadius(corner(shape) - line / 2), style = Stroke(line))
}

private val Steel = arrayOf(0f to 0xFF8E959C, 0.24f to 0xFFF4F6F8, 0.46f to 0xFFAAB1B8, 0.62f to 0xFFE9EDF0, 0.84f to 0xFF90979E, 1f to 0xFFC9CFD4)
private val DarkSteel = arrayOf(0f to 0xFF3C4147, 0.24f to 0xFF8B9299, 0.46f to 0xFF4B5157, 0.62f to 0xFF7B8289, 0.84f to 0xFF373C41, 1f to 0xFF5B6167)

/** The polished back, seen for a moment during the turn. Drawn mirrored, because it is looked at from behind. */
@Composable
fun SteelBack(shape: PlayerShape, dark: Boolean) {
  val steel = (if (dark) DarkSteel else Steel).map { (at, color) -> at to Color(color) }.toTypedArray()
  Box(
    Modifier.fillMaxSize()
      .graphicsLayer { scaleX = -1f }
      .background(Brush.linearGradient(*steel, start = Offset.Zero, end = Offset(Float.POSITIVE_INFINITY, 0f)))
      // Nothing on the front can be clicked through the back.
      .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
    Alignment.Center,
  ) {
    BasicText(
      "Clickwheel",
      Modifier.offset { IntOffset(0, ((height(shape, 706.dp.toPx()) - 706.dp.toPx()) / 2).roundToInt()) },
      TextStyle(color = Color(if (dark) 0xFF23272B else 0xFF5D646C), fontSize = 24.sp, fontWeight = FontWeight.Bold),
    )
  }
}
