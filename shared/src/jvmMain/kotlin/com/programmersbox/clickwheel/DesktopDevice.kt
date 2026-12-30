package com.programmersbox.clickwheel

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.programmersbox.clickwheel.data.ComputerMusic
import com.programmersbox.clickwheel.data.wholeComputer
import com.programmersbox.clickwheel.playback.FfmpegEngine
import com.programmersbox.clickwheel.playback.DesktopOtherPlayer
import com.programmersbox.clickwheel.playback.QueuePlayer
import com.programmersbox.clickwheel.playback.SystemControls
import dev.nucleusframework.core.runtime.NucleusUiThread
import java.io.File
import kotlinx.coroutines.MainScope

internal val os = System.getProperty("os.name").lowercase()
internal val isMac = os.startsWith("mac")
internal val isWindows = os.startsWith("windows")

/** A computer: plays the music files anywhere on it. Set CLICKWHEEL_MUSIC to search only one folder. */
class DesktopDevice(updates: AppUpdates? = null) {
  private val only = System.getenv("CLICKWHEEL_MUSIC")?.let(::File)
  private val music = ComputerMusic(
    roots = only?.let(::listOf) ?: wholeComputer(),
    musicFolder = only ?: System.getenv("XDG_MUSIC_DIR")?.let(::File) ?: home("Music"),
    indexFile = File(dataFolder(), "songs.json"),
  )
  private val engine = FfmpegEngine { NucleusUiThread.post(it) }
  private val controls = SystemControls(MainScope(), File(dataFolder(), "now-playing"), music::coverImage)
  private val player = QueuePlayer(engine) { now, song -> controls.show(now, song, engine.positionMs) }

  private val otherApps = if (DesktopOtherPlayer.isAvailable) DesktopOtherPlayer { NucleusUiThread.post(it) } else null

  val device = Device(
    music = music,
    player = player,
    volume = AppVolume(engine),
    settings = PreferenceDataStoreFactory.create { File(dataFolder(), "settings.preferences_pb") },
    version = System.getProperty("clickwheel.version").orEmpty(),
    features = Features(fullScreen = false, haptics = false),
    other = otherApps,
    updates = updates,
  )

  init {
    controls.connect(player)
    otherApps?.start()
  }

  /** Looks for added or removed files. */
  fun checkForMusic() = music.check()

  /** Called when the system's media controls ask for the window, or to quit. Only Linux does. */
  fun onWindowRequest(show: () -> Unit, quit: () -> Unit) {
    controls.onRaise = show
    controls.onQuit = quit
  }

  /** Takes the song off the system's media controls, and stops watching other apps. */
  fun close() {
    controls.close()
    otherApps?.close()
  }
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
