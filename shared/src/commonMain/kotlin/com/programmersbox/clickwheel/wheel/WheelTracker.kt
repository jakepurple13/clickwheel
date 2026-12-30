package com.programmersbox.clickwheel.wheel

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2

enum class WheelButton { Menu, Next, PlayPause, Previous }

/**
 * Turns finger positions on the wheel into scroll steps or a button press.
 * Positions are relative to the center of the wheel, y pointing down.
 */
class WheelTracker(private val degreesPerStep: Float = 17f) {
  private var last = 0f
  private var pending = 0f
  private var travelled = 0f
  private var lastTime = 0L

  /** Smoothed turning speed in degrees per second. */
  var speed = 0f
    private set

  fun down(x: Float, y: Float, timeMs: Long) {
    last = angle(x, y)
    pending = 0f
    travelled = 0f
    speed = 0f
    lastTime = timeMs
  }

  /** Continues the same turn from another place, such as where a second finger is. */
  fun follow(x: Float, y: Float) {
    last = angle(x, y)
  }

  /** Returns whole steps turned since the previous call; positive is clockwise. */
  fun move(x: Float, y: Float, timeMs: Long): Int {
    val now = angle(x, y)
    var delta = now - last
    if (delta > 180) delta -= 360
    if (delta < -180) delta += 360
    last = now
    pending += delta
    travelled += abs(delta)
    val elapsed = (timeMs - lastTime).coerceAtLeast(1)
    lastTime = timeMs
    speed = speed * 0.7f + abs(delta) * 1000f / elapsed * 0.3f
    val steps = (pending / degreesPerStep).toInt()
    pending -= steps * degreesPerStep
    return steps
  }

  /** The button under a lifted finger, or null when the wheel was turned instead of tapped. */
  fun tap(x: Float, y: Float): WheelButton? = if (travelled >= TAP_SLOP_DEGREES) null else buttonAt(x, y)

  companion object {
    const val TAP_SLOP_DEGREES = 8f

    fun buttonAt(x: Float, y: Float): WheelButton = buttonAt(angle(x, y))

    private fun buttonAt(angle: Float): WheelButton = when {
      angle > -135 && angle <= -45 -> WheelButton.Menu
      angle > -45 && angle <= 45 -> WheelButton.Next
      angle > 45 && angle <= 135 -> WheelButton.PlayPause
      else -> WheelButton.Previous
    }

    private fun angle(x: Float, y: Float) = atan2(y, x) * 180f / PI.toFloat()

    /** Rows to move per step: spinning fast through a long list covers more ground. */
    fun rowsPerStep(speed: Float, rows: Int): Int = when {
      rows < 40 || speed < 450 -> 1
      speed < 800 -> (rows / 100).coerceIn(2, 10)
      else -> (rows / 40).coerceIn(4, 60)
    }
  }
}
