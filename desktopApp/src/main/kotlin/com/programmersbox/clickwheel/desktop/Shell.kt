package com.programmersbox.clickwheel.desktop

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.programmersbox.clickwheel.AppUpdates
import com.programmersbox.clickwheel.DesktopDevice
import com.programmersbox.clickwheel.IpodState
import com.programmersbox.clickwheel.nav.Route
import com.programmersbox.clickwheel.ui.PlayerShape
import dev.nucleusframework.application.NucleusWindow
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Opens and closes the window, for its own buttons, the menus and the icon by the clock.
 *
 * Closing only hides the window. The music plays on, and the icon stays to bring the window back or to quit.
 */
@Stable
class Shell(private val desktop: DesktopDevice, val updates: AppUpdates?, private val exit: () -> Unit) {
  /** Null until the window has been drawn once. */
  var ipod by mutableStateOf<IpodState?>(null)
    private set
  var window by mutableStateOf<NucleusWindow?>(null)
    private set
  var visible by mutableStateOf(true)
    private set

  /** Tall or square, once the settings are known. */
  var shape: PlayerShape? = null

  /** Runs in step with the frames of the window. */
  private var frames: CoroutineScope? = null
  private var switching: Job? = null
  private var quitting = false

  val settings get() = ipod?.vm?.settings
  val song get() = ipod?.playing?.song
  val isPlaying get() = ipod?.playing?.isPlaying == true

  fun attach(ipod: IpodState, window: NucleusWindow, frames: CoroutineScope) {
    this.ipod = ipod
    this.window = window
    this.frames = frames
  }

  fun turnOn() = turn(on = true) {}

  fun open() {
    if (quitting) return
    visible = true
    window?.run { show(); setMinimized(false); toFront(); requestFocus() }
    turnOn()
  }

  fun open(route: Route) {
    ipod?.jumpTo(route)
    open()
  }

  fun close() {
    if (visible) turn(on = false) { visible = false }
  }

  fun quit() {
    if (quitting) return
    quitting = true
    ipod?.vm?.player?.run { if (now.isPlaying) togglePlaying() }
    if (visible && window?.isMinimized == false) turn(on = false, ::leave) else leave()
  }

  fun toggleShuffle() {
    ipod?.vm?.update { it.copy(shuffle = !it.shuffle) }
  }

  /** Ignored during a turn. */
  fun toggleSquare() {
    if (shape?.turning != true) ipod?.vm?.update { it.copy(square = !it.square) }
  }

  /** Quits at once, for a computer that is shutting down. */
  fun leave() {
    desktop.close()
    exit()
  }

  private fun turn(on: Boolean, then: () -> Unit) {
    val power = ipod?.vm?.power ?: return then()
    switching?.cancel()
    switching = frames?.launch {
      // A window behind others may not be drawn, and then an animation never ends.
      withTimeoutOrNull(if (on) 4.seconds else 2.seconds) { if (on) power.turnOn() else power.turnOff() } ?: power.jumpTo(on)
      then()
    }
  }
}
