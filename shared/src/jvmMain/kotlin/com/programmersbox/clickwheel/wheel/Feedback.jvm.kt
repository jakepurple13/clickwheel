package com.programmersbox.clickwheel.wheel

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.io.BufferedInputStream
import java.util.concurrent.Executors
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.FloatControl
import javax.sound.sampled.LineUnavailableException
import kotlin.math.log10

/** Computers do not vibrate, so only the click is heard. */
private class DesktopTouchFeedback : TouchFeedback {
  private val worker = Executors.newSingleThreadExecutor { Thread(it, "Clickwheel clicks").apply { isDaemon = true } }

  /** Several copies, so fast clicks can overlap. */
  private var clips = emptyList<Clip>()
  private var next = 0

  init {
    worker.execute {
      clips = try {
        List(4) {
          val sound = javaClass.getResourceAsStream("/click.wav")!!
          AudioSystem.getClip().apply { open(AudioSystem.getAudioInputStream(BufferedInputStream(sound))) }
        }
      } catch (_: LineUnavailableException) {
        emptyList()
      }
    }
  }

  override fun click(volume: Float) = worker.execute {
    val clip = clips.getOrNull(next++ % 4) ?: return@execute
    clip.stop()
    clip.framePosition = 0
    if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
      (clip.getControl(FloatControl.Type.MASTER_GAIN) as FloatControl).value = 20 * log10(volume)
    }
    clip.start()
  }

  override fun release() {
    worker.execute { clips.forEach(Clip::close) }
    worker.shutdown()
  }

  override fun tickHaptic() = Unit
  override fun pressHaptic() = Unit
  override fun confirmHaptic() = Unit
}

@Composable
actual fun rememberTouchFeedback(): TouchFeedback = remember { DesktopTouchFeedback() }
