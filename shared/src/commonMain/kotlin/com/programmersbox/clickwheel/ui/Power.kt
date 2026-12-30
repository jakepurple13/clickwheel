package com.programmersbox.clickwheel.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

private const val StartMs = 1900
private const val StopMs = 1300

/**
 * How the player looks at one moment of starting or stopping.
 *
 * @param see how solid the whole player is.
 * @param logo how bright the small wheel in the display is.
 * @param slide how far the screen has moved out to the right, from 0 to 1.
 * @param ring how much of the way around the wheel the light reaches.
 * @param glow how bright that light is.
 */
internal data class Look(
  val see: Float = 1f,
  val size: Float = 1f,
  val logo: Float = 0f,
  val screen: Float = 1f,
  val slide: Float = 0f,
  val ring: Float = 0f,
  val glow: Float = 0f,
)

private val OnLook = Look()
private val OffLook = Look(see = 0f, screen = 0f, slide = 1f)

/** Turns the player on and off: a small wheel lights up in the display while a light runs around the real one. */
@Stable
class Power {
  private enum class Stage { Off, Starting, On, Stopping }

  private var stage by mutableStateOf(Stage.Off)
  private val clock = Animatable(0f)

  internal val look
    get() = when (stage) {
      Stage.Off -> OffLook
      Stage.Starting -> startingLook(clock.value)
      Stage.On -> OnLook
      Stage.Stopping -> stoppingLook(clock.value)
    }
  val isOn get() = stage == Stage.On

  /** Solidity and size of the whole player, for a window that draws around it. */
  val see get() = look.see
  val size get() = look.size

  /** Goes on from where it was when the screen was rebuilt halfway. */
  suspend fun turnOn() {
    if (stage == Stage.On) return
    if (stage != Stage.Starting) clock.snapTo(0f)
    stage = Stage.Starting
    clock.animateTo(1f, tween((StartMs * (1 - clock.value)).toInt(), easing = LinearEasing))
    stage = Stage.On
  }

  suspend fun turnOff() {
    if (stage == Stage.Off) return
    clock.snapTo(0f)
    stage = Stage.Stopping
    clock.animateTo(1f, tween(StopMs, easing = LinearEasing))
    stage = Stage.Off
  }

  /** Someone who already uses the player should not have to wait for it. */
  fun skipStart() {
    if (stage == Stage.Starting) stage = Stage.On
  }

  /** Without animation, for a window that is not being drawn. */
  fun jumpTo(on: Boolean) {
    stage = if (on) Stage.On else Stage.Off
  }
}

private fun part(time: Float, from: Float, to: Float) = ((time - from) / (to - from)).coerceIn(0f, 1f)
private fun ease(x: Float) = if (x < 0.5f) 4 * x * x * x else 1 - (2 - 2 * x).let { it * it * it } / 2
private fun easeOut(x: Float) = 1 - (1 - x).let { it * it * it }

internal fun startingLook(time: Float) = Look(
  see = part(time, 0f, 0.1f),
  size = 0.96f + 0.04f * easeOut(part(time, 0f, 0.14f)),
  logo = part(time, 0.1f, 0.24f) * (1 - part(time, 0.68f, 0.76f)),
  screen = part(time, 0.7f, 0.72f),
  slide = 1 - ease(part(time, 0.7f, 0.96f)),
  ring = ease(part(time, 0.12f, 0.68f)),
  glow = 1 - part(time, 0.76f, 1f),
)

internal fun stoppingLook(time: Float) = Look(
  see = 1 - part(time, 0.76f, 1f),
  size = 1 - 0.04f * ease(part(time, 0.76f, 1f)),
  logo = part(time, 0.16f, 0.28f) * (1 - part(time, 0.6f, 0.74f)),
  screen = 1 - part(time, 0.22f, 0.24f),
  slide = ease(part(time, 0f, 0.24f)),
  ring = 1 - ease(part(time, 0.2f, 0.74f)),
  glow = part(time, 0f, 0.12f),
)

/** The small wheel in the dark display. The square player has no other wheel, so there the light runs around this one. */
@Composable
internal fun SmallWheel(power: Power, lit: Boolean) = Canvas(Modifier.fillMaxSize()) {
  val look = power.look
  val color = Color(0xFFEEF0F3).copy(alpha = look.logo)
  drawCircle(color, 24.dp.toPx(), style = Stroke(20.dp.toPx()))
  drawCircle(color, 7.5.dp.toPx())
  // Only together with the wheel, so it never crosses the moving screen.
  if (lit) drawLight(look.copy(glow = minOf(look.glow, look.logo)), 48.dp.toPx())
}

/** The light around a wheel, starting at the top. */
internal fun DrawScope.drawLight(look: Look, radius: Float) {
  if (look.ring < 0.002f || look.glow == 0f) return
  fun arc(width: Float, alpha: Float) = drawArc(
    Color(0xFF7CC4FF).copy(alpha = alpha * look.glow), -90f, 360 * look.ring, useCenter = false,
    topLeft = center - Offset(radius, radius), size = Size(radius * 2, radius * 2),
    style = Stroke(width.dp.toPx(), cap = StrokeCap.Round),
  )
  arc(18f, 0.1f)
  arc(11f, 0.22f)
  arc(4.5f, 1f)
}
