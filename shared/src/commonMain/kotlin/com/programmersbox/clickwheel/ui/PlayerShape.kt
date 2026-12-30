package com.programmersbox.clickwheel.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val TurnMs = 1000

// Moments of the turn, as shares of its length.
private const val BackAppears = 0.22f
private const val DisplaySwaps = 0.34f
private const val FrontReturns = 0.46f
private const val FacesFront = 0.72f
private const val WheelStarts = 0.18f
private const val WheelLands = 0.82f

private val Morph = CubicBezierEasing(0.55f, 0.05f, 0.25f, 1f)
private val SpeedUp = CubicBezierEasing(0.5f, 0f, 0.8f, 0.6f)
private val SlowDown = CubicBezierEasing(0.2f, 0.4f, 0.4f, 1f)

/** True when the tall player would be too small to use comfortably, or when a phone's screen is almost square itself. */
fun needsSquare(width: Dp, height: Dp): Boolean {
  val tooSmall = minOf(width.value / DesignWidth, height.value / DesignHeight) < 0.75f
  // An unfolded phone or a tablet has room for the tall player.
  val almostSquare = width < 600.dp && height < width * 1.25f
  return tooSmall || almostSquare
}

/**
 * Whether the player is tall or square, and how far it is between the two.
 *
 * The player makes one full turn. Its display changes while only the steel back can be seen, and the wheel shrinks
 * onto the play button as the front comes round again.
 */
@Stable
class PlayerShape(square: Boolean) {
  /** The shape it has, or is turning into. */
  var square by mutableStateOf(square)
    private set

  private val clock = Animatable(1f)
  private val time get() = clock.value

  val turning by derivedStateOf { time < 1f }
  val showsSquare by derivedStateOf { showsSquare(time, this.square) }
  val showsBack by derivedStateOf { time in BackAppears..FrontReturns }

  /** 0 is tall and 1 is square. */
  val squareness get() = toward(Morph.transform(time))

  /** 0 is a full wheel and 1 has shrunk to the size of the play button. */
  val wheelShrink get() = toward(Morph.transform(((time - WheelStarts) / (1 - WheelStarts)).coerceAtLeast(0f)))
  val wheelAlpha
    get() = (if (square) 1 - (time - WheelLands) / 0.14f else (time - 0.05f) / 0.13f).coerceIn(0f, 1f)

  /** Degrees around the upright axis. It turns the other way on the way back. */
  val angle get() = turnAngle(time) * if (square) 1 else -1

  suspend fun turnTo(square: Boolean) {
    if (square == this.square) return
    clock.snapTo(0f)
    this.square = square
    clock.animateTo(1f, tween(TurnMs, easing = LinearEasing))
  }

  private fun toward(progress: Float) = if (square) progress else 1 - progress
}

internal fun showsSquare(time: Float, target: Boolean) = if (time < DisplaySwaps) !target else target

internal fun turnAngle(time: Float): Float {
  fun part(from: Float, to: Float) = (time - from) / (to - from)
  return when {
    time < BackAppears -> 90 * SpeedUp.transform(part(0f, BackAppears))
    time < FrontReturns -> 90 + 180 * part(BackAppears, FrontReturns)
    time < FacesFront -> 270 + 90 * SlowDown.transform(part(FrontReturns, FacesFront))
    else -> 0f
  }
}
