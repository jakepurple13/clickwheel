package com.programmersbox.clickwheel

import com.programmersbox.clickwheel.ui.Battery
import com.programmersbox.clickwheel.ui.parsePmset
import com.programmersbox.clickwheel.ui.parseWindowsBattery
import com.programmersbox.clickwheel.ui.readLinuxBattery
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class BatteryTest {
  @Test fun mac() {
    val text = "Now drawing from '%s'\n -InternalBattery-0 (id=123)\t45%%; %s; 3:10 remaining present: true"
    assertEquals(Battery(0.45f, false), parsePmset(text.format("Battery Power", "discharging")))
    assertEquals(Battery(0.45f, true), parsePmset(text.format("AC Power", "charging")))
    assertEquals(null, parsePmset("Now drawing from 'AC Power'\n"))
  }

  @Test fun windows() {
    assertEquals(Battery(0.57f, false), parseWindowsBattery("57 1\r\n"))
    assertEquals(Battery(1f, true), parseWindowsBattery("100 2\r\n"))
    assertEquals(null, parseWindowsBattery("\r\n"))
  }

  @Test fun linux() {
    val supplies = Files.createTempDirectory("power").toFile()
    assertEquals(null, readLinuxBattery(supplies))
    val battery = supplies.resolve("BAT0").apply { mkdirs() }
    battery.resolve("capacity").writeText("80\n")
    battery.resolve("status").writeText("Discharging\n")
    assertEquals(Battery(0.8f, false), readLinuxBattery(supplies))
    supplies.deleteRecursively()
  }
}
