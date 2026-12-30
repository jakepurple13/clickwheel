package com.programmersbox.clickwheel.wheel

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import com.programmersbox.clickwheel.model.Settings

/** The device's vibration and click sound. */
interface TouchFeedback {
  fun tickHaptic()
  fun pressHaptic()
  fun confirmHaptic()
  fun click(volume: Float)
  fun release()
}

@Composable
expect fun rememberTouchFeedback(): TouchFeedback

/** What the wheel feels and sounds like, following the user's settings. */
class Feedback(private val device: TouchFeedback, private val settings: () -> Settings?) {
  /** One notch of the wheel. */
  fun tick() {
    if (settings()?.haptics == true) device.tickHaptic()
    click(0.35f)
  }

  fun press() {
    if (settings()?.haptics == true) device.pressHaptic()
    click(0.6f)
  }

  fun confirm() {
    if (settings()?.haptics == true) device.confirmHaptic()
  }

  private fun click(volume: Float) {
    if (settings()?.clicker == true) device.click(volume)
  }
}

@Composable
fun rememberFeedback(settings: () -> Settings?): Feedback {
  val device = rememberTouchFeedback()
  DisposableEffect(device) { onDispose(device::release) }
  return remember(device) { Feedback(device, settings) }
}
