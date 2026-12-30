package com.programmersbox.clickwheel.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.systemGestureExclusion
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

@Composable
actual fun rememberBattery(): Battery? {
  var battery by remember { mutableStateOf(Battery(1f, false)) }
  val context = LocalContext.current
  DisposableEffect(context) {
    val receiver = object : BroadcastReceiver() {
      override fun onReceive(context: Context, intent: Intent) {
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        battery = Battery(
          level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, scale) / scale.toFloat(),
          plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0,
        )
      }
    }
    context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    onDispose { context.unregisterReceiver(receiver) }
  }
  return battery
}

/** While the bars are hidden, a swipe from the edge shows them for a moment. */
@Composable
actual fun SystemBars(hidden: Boolean, dark: Boolean) {
  val window = LocalActivity.current?.window ?: return
  // Dialogs and other apps can bring the bars back, so apply again each time focus returns.
  val focused = LocalWindowInfo.current.isWindowFocused
  // Edge-to-edge puts its own icon color back when the screen changes, for example when a flip phone is closed.
  val screen = LocalConfiguration.current
  LaunchedEffect(window, hidden, dark, focused, screen) {
    WindowCompat.getInsetsController(window, window.decorView).apply {
      systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      isAppearanceLightStatusBars = !dark
      isAppearanceLightNavigationBars = !dark
      if (hidden) hide(WindowInsetsCompat.Type.systemBars()) else show(WindowInsetsCompat.Type.systemBars())
    }
  }
}

actual fun Modifier.keepFromBackSwipe(area: (LayoutCoordinates) -> Rect) = systemGestureExclusion(area)
