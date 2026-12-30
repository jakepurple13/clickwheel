package com.programmersbox.clickwheel

import com.programmersbox.clickwheel.ui.Look
import com.programmersbox.clickwheel.ui.startingLook
import com.programmersbox.clickwheel.ui.stoppingLook
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PowerTest {
  @Test fun startsInvisibleAndEndsAtRest() {
    assertEquals(0f, startingLook(0f).see)
    val end = startingLook(1f)
    assertEquals(Look(), end.copy(ring = 0f))
    assertEquals(0f, end.glow)
  }

  @Test fun stopsFromRestAndEndsInvisible() {
    assertEquals(Look(), stoppingLook(0f).copy(ring = 0f))
    assertEquals(0f, stoppingLook(1f).see)
  }

  @Test fun theScreenOnlyAppearsOrVanishesWhileOutOfTheWay() = repeat(101) {
    listOf(startingLook(it / 100f), stoppingLook(it / 100f)).forEach { look ->
      if (look.screen in 0.01f..0.99f) assertTrue(look.slide > 0.98f)
    }
  }

  @Test fun nothingJumps() {
    listOf(::startingLook, ::stoppingLook).forEach { look ->
      List(1001) { look(it / 1000f) }.zipWithNext().forEach { (a, b) ->
        listOf(a.see - b.see, a.size - b.size, a.logo - b.logo, a.slide - b.slide, a.ring - b.ring, a.glow - b.glow)
          .forEach { assertTrue(abs(it) < 0.02f) }
      }
    }
  }
}
