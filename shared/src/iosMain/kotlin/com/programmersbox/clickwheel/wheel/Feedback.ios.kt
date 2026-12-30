package com.programmersbox.clickwheel.wheel

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioPlayer
import platform.Foundation.NSBundle
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.UIKit.UINotificationFeedbackGenerator
import platform.UIKit.UINotificationFeedbackType
import platform.UIKit.UISelectionFeedbackGenerator

@OptIn(ExperimentalForeignApi::class)
private class AppleTouchFeedback : TouchFeedback {
  private val tick = UISelectionFeedbackGenerator()
  private val press = UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleLight)
  private val confirm = UINotificationFeedbackGenerator()

  /** Several copies, so fast clicks can overlap. */
  private val clicks = NSBundle.mainBundle.URLForResource("click", "wav")?.let { sound ->
    List(4) { AVAudioPlayer(contentsOfURL = sound, error = null).apply { prepareToPlay() } }
  }.orEmpty()
  private var next = 0

  override fun tickHaptic() {
    tick.selectionChanged()
    tick.prepare()
  }

  override fun pressHaptic() = press.impactOccurred()

  override fun confirmHaptic() = confirm.notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeSuccess)

  override fun click(volume: Float) {
    val player = clicks.getOrNull(next++ % 4) ?: return
    player.volume = volume
    player.currentTime = 0.0
    player.play()
  }

  override fun release() = clicks.forEach { it.stop() }
}

@Composable
actual fun rememberTouchFeedback(): TouchFeedback = remember { AppleTouchFeedback() }
