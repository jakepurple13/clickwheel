package com.programmersbox.clickwheel.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import com.programmersbox.clickwheel.playback.observe
import platform.Foundation.NSNotificationCenter
import platform.UIKit.UIDevice
import platform.UIKit.UIDeviceBatteryLevelDidChangeNotification
import platform.UIKit.UIDeviceBatteryState
import platform.UIKit.UIDeviceBatteryStateDidChangeNotification

@Composable
actual fun rememberBattery(): Battery? {
  var battery by remember { mutableStateOf<Battery?>(null) }
  DisposableEffect(Unit) {
    val device = UIDevice.currentDevice
    device.batteryMonitoringEnabled = true
    fun read() {
      // Below zero means unknown, as on the simulator.
      battery = device.batteryLevel.takeIf { it >= 0 }?.let {
        Battery(it, plugged = device.batteryState != UIDeviceBatteryState.UIDeviceBatteryStateUnplugged)
      }
    }
    read()
    val observers = listOf(
      observe(UIDeviceBatteryLevelDidChangeNotification) { read() },
      observe(UIDeviceBatteryStateDidChangeNotification) { read() },
    )
    onDispose { observers.forEach { NSNotificationCenter.defaultCenter.removeObserver(it) } }
  }
  return battery
}

/** The Swift side owns the status bar. */
internal var onSystemBars: (hidden: Boolean, dark: Boolean) -> Unit = { _, _ -> }

@Composable
actual fun SystemBars(hidden: Boolean, dark: Boolean) {
  LaunchedEffect(hidden, dark) { onSystemBars(hidden, dark) }
}

/** The back swipe is switched off for the whole app instead. */
actual fun Modifier.keepFromBackSwipe(area: (LayoutCoordinates) -> Rect) = this
