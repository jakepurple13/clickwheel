package com.programmersbox.clickwheel.wheel

import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import com.programmersbox.clickwheel.shared.R

private class AndroidTouchFeedback(private val view: View) : TouchFeedback {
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

  override fun tickHaptic() =
    haptic(if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK)

  override fun pressHaptic() = haptic(HapticFeedbackConstants.VIRTUAL_KEY)

  override fun confirmHaptic() =
    haptic(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS)

  override fun click(volume: Float) {
    sounds.play(click, volume, volume, 1, 0, 1f)
  }

  override fun release() = sounds.release()

  private fun haptic(kind: Int) {
    view.performHapticFeedback(kind)
  }
}

@Composable
actual fun rememberTouchFeedback(): TouchFeedback {
  val view = LocalView.current
  return remember(view) { AndroidTouchFeedback(view) }
}
