package com.programmersbox.clickwheel.playback

import com.programmersbox.clickwheel.model.Song
import java.nio.ShortBuffer
import java.util.concurrent.locks.ReentrantLock
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.LineUnavailableException
import javax.sound.sampled.SourceDataLine
import kotlin.concurrent.thread
import kotlin.concurrent.withLock
import org.bytedeco.javacv.FFmpegFrameGrabber
import org.bytedeco.javacv.FrameGrabber

private const val RATE = 44_100
private const val CHANNELS = 2

/**
 * Decodes with FFmpeg and plays through Java's sound system.
 *
 * @param onMain runs a callback on the main thread.
 */
class FfmpegEngine(private val onMain: (() -> Unit) -> Unit) : AudioEngine {
  override var onEnd = {}
  override var onError = {}
  private var track: Track? = null

  /** Loudness from 0 to 1. */
  @Volatile var gain = 1f

  override val positionMs get() = track?.positionMs ?: 0

  override fun load(song: Song) {
    track?.close()
    track = Track(song.location)
  }

  override fun play() {
    track?.setPaused(false)
  }

  override fun pause() {
    track?.setPaused(true)
  }

  override fun seekTo(ms: Long) {
    track?.seek(ms)
  }

  override fun release() {
    track?.close()
    track = null
  }

  /** One song on its own thread, which waits whenever the song is paused. */
  private inner class Track(private val path: String) {
    private val lock = ReentrantLock()
    private val changed = lock.newCondition()
    private var paused = true
    private var closed = false
    private var seekMs: Long? = null
    private var line: SourceDataLine? = null

    /** Where in the song, and at which frame of [line], playback last started from. */
    private var baseMs = 0L
    private var baseFrame = 0L

    val positionMs: Long
      get() = lock.withLock {
        seekMs ?: (baseMs + ((line?.longFramePosition ?: baseFrame) - baseFrame) * 1000 / RATE)
      }

    init {
      thread(isDaemon = true, name = "Clickwheel audio") { run() }
    }

    fun setPaused(value: Boolean) = lock.withLock {
      paused = value
      if (value) line?.stop() else line?.start()
      changed.signalAll()
    }

    fun seek(ms: Long) = lock.withLock {
      seekMs = ms
      line?.flush()
      changed.signalAll()
    }

    fun close() = lock.withLock {
      closed = true
      line?.stop()
      line?.flush()
      changed.signalAll()
    }

    private fun run() {
      val finished = try {
        playFile()
      } catch (_: FrameGrabber.Exception) {
        null
      } catch (_: LineUnavailableException) {
        null
      }
      onMain {
        if (track !== this || lock.withLock { closed }) return@onMain
        if (finished == null) onError() else if (finished) onEnd()
      }
    }

    /** Returns true when the song played to its end. */
    private fun playFile(): Boolean {
      val source = FFmpegFrameGrabber(path)
      source.audioChannels = CHANNELS
      source.sampleRate = RATE
      source.sampleMode = FrameGrabber.SampleMode.SHORT
      try {
        source.start()
        val format = AudioFormat(RATE.toFloat(), 16, CHANNELS, true, false)
        val output = AudioSystem.getSourceDataLine(format)
        // A fifth of a second: short enough that volume changes feel immediate.
        output.open(format, RATE / 5 * format.frameSize)
        try {
          lock.withLock {
            line = output
            if (!paused) output.start()
          }
          while (true) {
            val seek = lock.withLock {
              while (paused && !closed && seekMs == null) changed.await()
              if (closed) return false
              seekMs
            }
            if (seek != null) {
              source.setAudioTimestamp(seek * 1000)
              lock.withLock {
                // Another seek may have arrived meanwhile; then the loop handles that one next.
                if (seekMs == seek) seekMs = null
                output.flush()
                baseMs = seek
                baseFrame = output.longFramePosition
              }
              continue
            }
            val frame = source.grabSamples()
            if (frame == null) {
              if (finish(output)) return true
              continue
            }
            val samples = frame.samples?.firstOrNull() as? ShortBuffer ?: continue
            write(output, samples)
          }
        } finally {
          lock.withLock { line = null }
          output.close()
        }
      } finally {
        source.close()
      }
    }

    private fun write(output: SourceDataLine, samples: ShortBuffer) {
      val loudness = gain
      val bytes = ByteArray(samples.remaining() * 2)
      var at = 0
      while (samples.hasRemaining()) {
        val value = (samples.get() * loudness).toInt()
        bytes[at++] = value.toByte()
        bytes[at++] = (value shr 8).toByte()
      }
      var sent = 0
      while (sent < bytes.size) {
        lock.withLock {
          while (paused && !closed && seekMs == null) changed.await()
          if (closed || seekMs != null) return
        }
        // Never ask for more than fits, so a pause or seek is noticed without waiting on the sound card.
        val room = output.available().coerceAtMost(bytes.size - sent) / 4 * 4
        if (room == 0) Thread.sleep(5) else sent += output.write(bytes, sent, room)
      }
    }

    /** Waits for the last samples to be heard. Returns false when a seek interrupts. */
    private fun finish(output: SourceDataLine): Boolean {
      while (output.available() < output.bufferSize) {
        lock.withLock {
          while (paused && !closed && seekMs == null) changed.await()
          if (closed || seekMs != null) return false
        }
        Thread.sleep(10)
      }
      return true
    }
  }
}
