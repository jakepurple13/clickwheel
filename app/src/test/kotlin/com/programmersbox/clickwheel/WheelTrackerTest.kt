package com.programmersbox.clickwheel

import com.programmersbox.clickwheel.wheel.WheelButton
import com.programmersbox.clickwheel.wheel.WheelTracker
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WheelTrackerTest {
  private val wheel = WheelTracker()
  private fun x(deg: Int) = 100 * cos(Math.toRadians(deg.toDouble())).toFloat()
  private fun y(deg: Int) = 100 * sin(Math.toRadians(deg.toDouble())).toFloat()

  private fun drag(from: Int, to: Int): Int {
    wheel.down(x(from), y(from), 0)
    var steps = 0
    var time = 0L
    val range = if (to > from) from..to step 5 else from downTo to step 5
    for (d in range) steps += wheel.move(x(d), y(d), time++.times(16))
    return steps
  }

  @Test fun clockwiseIsPositive() = assertEquals(5, drag(0, 90))
  @Test fun counterClockwiseIsNegative() = assertEquals(-5, drag(90, 0))
  @Test fun crossingTheLeftEdgeDoesNotJump() = assertEquals(2, drag(160, 200))

  @Test fun tapFindsTheButton() {
    for ((deg, button) in listOf(-90 to WheelButton.Menu, 0 to WheelButton.Next, 90 to WheelButton.PlayPause, 180 to WheelButton.Previous)) {
      wheel.down(x(deg), y(deg), 0)
      assertEquals(button, wheel.tap(x(deg), y(deg)))
    }
  }

  @Test fun dragEndingOnAButtonDoesNotPressIt() {
    drag(0, 90)
    assertNull(wheel.tap(x(90), y(90)))
  }

  @Test fun anotherFingerCarriesOnWithoutAJump() {
    assertEquals(5, drag(0, 90))
    wheel.follow(x(200), y(200))
    assertEquals(0, wheel.move(x(205), y(205), 400))
    assertEquals(1, wheel.move(x(222), y(222), 416))
  }

  @Test fun longListsSpeedUpOnlyWhenSpunFast() {
    assertEquals(1, WheelTracker.rowsPerStep(200f, 5000))
    assertEquals(1, WheelTracker.rowsPerStep(2000f, 20))
    assertEquals(60, WheelTracker.rowsPerStep(2000f, 5000))
  }
}
