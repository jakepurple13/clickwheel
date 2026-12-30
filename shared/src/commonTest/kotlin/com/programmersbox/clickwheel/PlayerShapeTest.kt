package com.programmersbox.clickwheel

import androidx.compose.ui.unit.dp
import com.programmersbox.clickwheel.ui.needsSquare
import com.programmersbox.clickwheel.ui.showsSquare
import com.programmersbox.clickwheel.ui.turnAngle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlayerShapeTest {
  @Test fun wholePhonesStayTall() {
    assertEquals(false, needsSquare(360.dp, 780.dp))
    assertEquals(false, needsSquare(320.dp, 568.dp))
    assertEquals(false, needsSquare(840.dp, 900.dp))
  }

  @Test fun splitScreensAndFlipCoversAreSquare() {
    assertEquals(true, needsSquare(360.dp, 380.dp))
    assertEquals(true, needsSquare(345.dp, 330.dp))
    assertEquals(true, needsSquare(180.dp, 780.dp))
  }

  @Test fun almostSquarePhonesAreSquare() {
    assertEquals(true, needsSquare(432.dp, 496.dp))
    assertEquals(true, needsSquare(496.dp, 432.dp))
    assertEquals(false, needsSquare(411.dp, 640.dp))
  }

  @Test fun theDisplayChangesOnlyWhileTheBackShows() = repeat(100) {
    val swapped = showsSquare((it + 1) / 100f, target = true) != showsSquare(it / 100f, target = true)
    if (swapped) assertTrue(turnAngle(it / 100f) in 91f..269f)
  }

  @Test fun turnsOnceAndNeverJumps() {
    assertEquals(0f, turnAngle(0f))
    assertEquals(0f, turnAngle(1f))
    val angles = List(720) { turnAngle(it / 1000f) }
    assertTrue(angles.zipWithNext().all { (a, b) -> b - a in 0f..3f })
    assertTrue(angles.last() > 359f)
  }
}
