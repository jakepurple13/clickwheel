package com.programmersbox.clickwheel.wheel

import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import com.programmersbox.clickwheel.R
import com.programmersbox.clickwheel.model.Settings

/** What the wheel feels and sounds like. */
class Feedback(private val view: View, private val settings: () -> Settings?) {
  private val sounds = SoundPool.Builder()
    .setMaxStreams(4)
    .setAudioAttributes(
      AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build(),
    )
    .build()
  private val click = sounds.load(view.context, R.raw.click, 1)

  /** One notch of the wheel. */
  fun tick() {
    haptic(if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK)
    click(0.35f)
  }

  fun press() {
    haptic(HapticFeedbackConstants.VIRTUAL_KEY)
    click(0.6f)
  }

  fun confirm() =
    haptic(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS)

  fun release() = sounds.release()

  private fun haptic(kind: Int) {
    if (settings()?.haptics == true) view.performHapticFeedback(kind)
  }

  private fun click(volume: Float) {
    if (settings()?.clicker == true) sounds.play(click, volume, volume, 1, 0, 1f)
  }
}

@Composable
fun rememberFeedback(settings: () -> Settings?): Feedback {
  val view = LocalView.current
  val feedback = remember(view) { Feedback(view, settings) }
  DisposableEffect(feedback) { onDispose(feedback::release) }
  return feedback
}
