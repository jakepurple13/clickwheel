package com.programmersbox.clickwheel.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import com.programmersbox.clickwheel.isMac
import com.programmersbox.clickwheel.isWindows
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Java cannot read the battery, so ask the system twice a minute. */
@Composable
actual fun rememberBattery(): Battery? {
  val battery by produceState<Battery?>(null) {
    while (true) {
      value = withContext(Dispatchers.IO) { readBattery() }
      delay(30.seconds)
    }
  }
  return battery
}

private fun readBattery(): Battery? = when {
  isMac -> output("pmset", "-g", "batt")?.let(::parsePmset)
  isWindows -> output(
    "powershell", "-NoProfile", "-Command",
    "Get-CimInstance Win32_Battery | ForEach-Object { \"\$(\$_.EstimatedChargeRemaining) \$(\$_.BatteryStatus)\" }",
  )?.let(::parseWindowsBattery)
  else -> readLinuxBattery(File("/sys/class/power_supply"))
}

internal fun parsePmset(text: String): Battery? {
  val level = Regex("""InternalBattery.*?(\d+)%""").find(text)?.groupValues?.get(1)?.toFloat() ?: return null
  return Battery(level / 100, plugged = "'AC Power'" in text)
}

/** Reads "57 1": the level, then a status where 1, 4 and 5 mean running on the battery. */
internal fun parseWindowsBattery(text: String): Battery? {
  val (level, status) = text.trim().lines().first().split(' ').mapNotNull(String::toIntOrNull).takeIf { it.size == 2 } ?: return null
  return Battery(level.coerceAtMost(100) / 100f, plugged = status !in setOf(1, 4, 5))
}

internal fun readLinuxBattery(supplies: File): Battery? = try {
  supplies.listFiles().orEmpty().firstOrNull { it.name.startsWith("BAT") }?.let {
    Battery(
      File(it, "capacity").readText().trim().toFloat() / 100,
      plugged = File(it, "status").readText().trim() != "Discharging",
    )
  }
} catch (_: IOException) {
  null
}

private fun output(vararg command: String): String? = try {
  val process = ProcessBuilder(*command).redirectErrorStream(true).start()
  val text = process.inputStream.bufferedReader().readText()
  if (process.waitFor(5, TimeUnit.SECONDS)) text else null
} catch (_: IOException) {
  null
}

/** A window has no phone bars to hide. */
@Composable
actual fun SystemBars(hidden: Boolean, dark: Boolean) = Unit

actual fun Modifier.keepFromBackSwipe(area: (LayoutCoordinates) -> Rect) = this
