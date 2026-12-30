package com.programmersbox.clickwheel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.programmersbox.clickwheel.model.Library
import com.programmersbox.clickwheel.model.Repeat
import com.programmersbox.clickwheel.model.Settings
import com.programmersbox.clickwheel.model.ThemeColor
import com.programmersbox.clickwheel.nav.Action
import com.programmersbox.clickwheel.nav.Route
import com.programmersbox.clickwheel.nav.Row
import com.programmersbox.clickwheel.nav.buildRows
import com.programmersbox.clickwheel.playback.Playing
import com.programmersbox.clickwheel.wheel.WheelButton
import com.programmersbox.clickwheel.wheel.WheelTracker

/** Connects the wheel to whichever screen is on top of the back stack. */
class IpodState(
  val vm: IpodViewModel,
  val stack: NavBackStack<NavKey>,
  private val requestPermission: () -> Unit,
) {
  val top: Route get() = stack.last() as Route

  /** True while the wheel seeks through the song instead of changing the volume. */
  var seeking by mutableStateOf(false)
    private set

  /** Which way the last skip went, so the next song slides in from that side. */
  var skipDirection by mutableIntStateOf(1)
    private set

  /** Counts rows added to On-The-Go, to flash the row each time. */
  var flash by mutableIntStateOf(0)
    private set

  /** True after moving with keys, when a touch display must show which row is selected. */
  var pointing by mutableStateOf(false)
    private set

  private data class RowsKey(val route: Route, val library: Library?, val settings: Settings?, val otherApp: String?, val update: String?)
  private var cached: Pair<RowsKey, List<Row>>? = null

  /** The app in the main menu's last row, "" when no other app plays, or null where that is unknown. */
  val otherApp: String? get() = vm.device.other?.let { it.now?.app.orEmpty() }

  /** See [AppUpdates.status]. */
  val update: String? get() = vm.device.updates?.status

  /** True while the controls work on another app instead of the own queue. */
  private val controlsOther get() = top == Route.Other

  /** What the screen, the small player and the menus show. */
  val playing: Playing get() = playing(top)

  fun playing(route: Route): Playing {
    if (route == Route.Other) return vm.device.other?.now.let { Playing(it?.song, it?.isPlaying == true, it?.let { "From ${it.app}" }) }
    val now = vm.player.now
    return Playing(vm.library?.song(now.songId), now.isPlaying, if (now.count > 0) "${now.index + 1} of ${now.count}" else null)
  }

  fun positionMs(route: Route = top) = if (route == Route.Other) vm.device.other?.positionMs ?: 0 else vm.player.positionMs

  fun seekTo(ms: Long) {
    if (controlsOther) vm.device.other?.seekTo(ms) else vm.player.seekTo(ms)
  }

  fun togglePlaying() {
    if (controlsOther) vm.device.other?.run { if (now != null) togglePlaying() } else vm.player.togglePlaying()
  }

  fun changeVolume(steps: Int): Boolean =
    vm.changeVolume(steps, vm.device.other?.volume?.takeIf { controlsOther } ?: vm.device.volume)

  fun rows(route: Route): List<Row> {
    val key = RowsKey(route, vm.library, vm.settings, otherApp, update)
    cached?.let { if (it.first == key) return it.second }
    return buildRows(route, key.library ?: Library(emptyList()), key.settings ?: Settings(), vm.device.features, key.otherApp, key.update, vm.device.version)
      .also { if (route == top) cached = key to it }
  }

  fun selected(route: Route) = (vm.selection[route] ?: 0).coerceIn(0, (rows(route).size - 1).coerceAtLeast(0))

  /** Handles wheel steps. Returns false when nothing moved, so the edge of a list can be felt. */
  fun scroll(steps: Int, speed: Float): Boolean {
    if (!vm.hasPermission) return false
    val route = top
    if (route is Route.Deal) return false
    if (route == Route.NowPlaying || route == Route.Other) return if (seeking) seek(steps) else changeVolume(steps)
    pointing = true
    val count = rows(route).size
    if (count == 0) return false
    val before = selected(route)
    val after = (before + steps * WheelTracker.rowsPerStep(speed, count)).coerceIn(0, count - 1)
    if (after == before) return false
    vm.selection[route] = after
    if (route == Route.Theme) vm.previewTheme = ThemeColor.entries[after]
    return true
  }

  private fun seek(steps: Int): Boolean {
    val song = playing.song ?: return false
    val before = positionMs()
    val after = (before + steps * 5000L).coerceIn(0, (song.durationMs - 1000).coerceAtLeast(0))
    seekTo(after)
    return after != before
  }

  fun select() {
    if (!vm.hasPermission) return requestPermission()
    val route = top
    if (route == Route.NowPlaying || route == Route.Other) {
      // A live stream has no length, so there is nowhere to go in it.
      val length = playing.song?.durationMs ?: 0
      seeking = !seeking && length > 0
      return
    }
    val rows = rows(route)
    val row = rows.getOrNull(selected(route)) ?: return vm.refresh()
    when (val action = row.action) {
      is Action.Go -> open(action.route)
      is Action.Play -> {
        if (action.song.id != vm.player.now.songId) {
          val songs = rows.mapNotNull { it.song }
          vm.player.play(songs, songs.indexOf(action.song))
        }
        open(Route.NowPlaying)
      }
      Action.ShuffleAll -> vm.library?.songs?.randomOrNull()?.let { open(Route.Deal(it.id)) } ?: open(Route.Songs)
      Action.CycleAppearance -> vm.update { it.copy(appearance = it.appearance.next()) }
      Action.CycleStyle -> vm.update { it.copy(style = it.style.next()) }
      Action.ToggleFullScreen -> vm.update { it.copy(fullScreen = !it.fullScreen) }
      Action.ToggleShuffle -> vm.update { it.copy(shuffle = !it.shuffle) }
      Action.CycleRepeat -> vm.update { it.copy(repeat = it.repeat.next()) }
      Action.ToggleClicker -> vm.update { it.copy(clicker = !it.clicker) }
      Action.ToggleHaptics -> vm.update { it.copy(haptics = !it.haptics) }
      Action.None -> Unit
      Action.Update -> vm.device.updates?.act()
      is Action.PickTheme -> {
        vm.update { it.copy(theme = action.theme) }
        back()
      }
    }
  }

  fun tap(index: Int) {
    val route = top
    pointing = false
    vm.selection[route] = index
    if (route == Route.Theme) vm.previewTheme = ThemeColor.entries[index]
    select()
  }

  /** Holding the middle button adds a song to On-The-Go, or removes it from there. */
  fun hold(): Boolean {
    val route = top
    val song = rows(route).getOrNull(selected(route))?.song ?: return false
    if (route == Route.OnTheGo) vm.update { it.copy(onTheGo = it.onTheGo - song.id) }
    else {
      vm.update { it.copy(onTheGo = it.onTheGo - song.id + song.id) }
      flash++
    }
    return true
  }

  fun hold(index: Int) {
    vm.selection[top] = index
    hold()
  }

  fun press(button: WheelButton) {
    when (button) {
      WheelButton.Menu -> back()
      WheelButton.PlayPause -> togglePlaying()
      WheelButton.Next -> skip(1)
      WheelButton.Previous -> skip(-1)
    }
  }

  private fun skip(direction: Int) {
    skipDirection = direction
    if (controlsOther) vm.device.other?.run { if (now != null) if (direction > 0) next() else previous() }
    else if (direction > 0) vm.player.next() else vm.player.previous()
  }

  fun back() {
    if (stack.size < 2) return
    if (top == Route.Theme) vm.previewTheme = null
    seeking = false
    stack.removeAt(stack.lastIndex)
    // Return to the song that is playing, so its title has a row to fly back to.
    val playing = vm.player.now.songId ?: return
    val index = rows(top).indexOfFirst { it.song?.id == playing }
    if (index >= 0) vm.selection[top] = index
  }

  /** Leaves every screen but the first. */
  fun home() {
    pointing = false
    if (top == Route.Theme) vm.previewTheme = null
    seeking = false
    while (stack.size > 1) stack.removeAt(stack.lastIndex)
  }

  fun go(route: Route) {
    pointing = false
    open(route)
  }

  /** Opens a screen from outside the player, such as a menu, with only Home below it. */
  fun jumpTo(route: Route) {
    if (route == top) return
    home()
    if (route != Route.Main) go(route)
  }

  /** Plays everything in a new order, without the dealt cards. */
  fun shuffleAll() {
    val songs = vm.library?.songs.orEmpty()
    if (songs.isEmpty()) return
    vm.update { it.copy(shuffle = true) }
    vm.player.play(songs, songs.indices.random())
  }

  /** Play or pause. With nothing chosen yet, plays everything shuffled. */
  fun playOrShuffle() = if (!controlsOther && vm.player.now.songId == null) shuffleAll() else togglePlaying()

  /** Starts the shuffled queue and swaps the dealt cards for Now Playing. */
  fun finishDeal(songId: Long) {
    if (top != Route.Deal(songId)) return
    val songs = vm.library?.songs.orEmpty()
    vm.update { it.copy(shuffle = true) }
    vm.player.play(songs, songs.indexOfFirst { it.id == songId }.coerceAtLeast(0))
    stack[stack.lastIndex] = Route.NowPlaying
  }

  private fun open(route: Route) {
    if (route in stack) return
    vm.selection[route] = if (route == Route.Theme) vm.settings?.theme?.ordinal ?: 0 else 0
    stack.add(route)
  }
}
