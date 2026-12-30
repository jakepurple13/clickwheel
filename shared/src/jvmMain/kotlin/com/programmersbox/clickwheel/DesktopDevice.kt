package com.programmersbox.clickwheel

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.programmersbox.clickwheel.data.ComputerMusic
import com.programmersbox.clickwheel.data.wholeComputer
import com.programmersbox.clickwheel.playback.FfmpegEngine
import com.programmersbox.clickwheel.playback.QueuePlayer
import java.awt.EventQueue
import java.io.File

internal val os = System.getProperty("os.name").lowercase()
internal val isMac = os.startsWith("mac")
internal val isWindows = os.startsWith("windows")

/** A computer: plays the music files anywhere on it. Set CLICKWHEEL_MUSIC to search only one folder. */
class DesktopDevice {
  private val only = System.getenv("CLICKWHEEL_MUSIC")?.let(::File)
  private val music = ComputerMusic(
    roots = only?.let(::listOf) ?: wholeComputer(),
    musicFolder = only ?: System.getenv("XDG_MUSIC_DIR")?.let(::File) ?: home("Music"),
    indexFile = File(dataFolder(), "songs.json"),
  )
  private val engine = FfmpegEngine { EventQueue.invokeLater(it) }

  val device = Device(
    music = music,
    player = QueuePlayer(engine),
    volume = AppVolume(engine),
    settings = PreferenceDataStoreFactory.create { File(dataFolder(), "settings.preferences_pb") },
    features = Features(fullScreen = false, haptics = false),
  )

  /** Looks for added or removed files. */
  fun checkForMusic() = music.check()
}

/** The app's own loudness, below whatever the computer is set to. */
private class AppVolume(private val engine: FfmpegEngine) : VolumeControl {
  override val max = 16
  override var level = max
    set(value) {
      field = value
      // Squared, because hearing is not linear: half way should sound about half as loud.
      engine.gain = (value / max.toFloat()).let { it * it }
    }
}

private fun home(vararg path: String) = path.fold(File(System.getProperty("user.home")), ::File)

private fun dataFolder(): File = System.getenv("CLICKWHEEL_DATA")?.let(::File) ?: when {
  isMac -> home("Library", "Application Support", "Clickwheel")
  isWindows -> File(System.getenv("APPDATA") ?: home("AppData", "Roaming").path, "Clickwheel")
  else -> File(System.getenv("XDG_DATA_HOME") ?: home(".local", "share").path, "clickwheel")
}
