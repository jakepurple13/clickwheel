package com.programmersbox.clickwheel.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import dev.nucleusframework.systeminfo.SystemInfo
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Asks the system twice a minute. */
@Composable
actual fun rememberBattery(): Battery? {
  val battery by produceState<Battery?>(null) {
    while (true) {
      value = withContext(Dispatchers.IO) { SystemInfo.batteryInfo()?.let { Battery(it.stateOfCharge.coerceIn(0f, 1f), it.isPluggedIn) } }
      delay(30.seconds)
    }
  }
  return battery
}

/** A window has no phone bars to hide. */
@Composable
actual fun SystemBars(hidden: Boolean, dark: Boolean) = Unit

actual fun Modifier.keepFromBackSwipe(area: (LayoutCoordinates) -> Rect) = this
