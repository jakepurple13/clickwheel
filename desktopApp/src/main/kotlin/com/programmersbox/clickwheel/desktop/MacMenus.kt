package com.programmersbox.clickwheel.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.programmersbox.clickwheel.nav.Route
import com.programmersbox.clickwheel.wheel.WheelButton
import dev.nucleusframework.launcher.macos.DockMenuItem
import dev.nucleusframework.launcher.macos.MacOsDockMenu
import dev.nucleusframework.menu.macos.NativeKey
import dev.nucleusframework.menu.macos.NativeKeyShortcut
import dev.nucleusframework.menu.macos.NativeMenuBar
import dev.nucleusframework.menu.macos.NativeMenuScope

/** The menus at the top of the screen. */
@Composable
fun MacMenuBar(shell: Shell) = NativeMenuBar {
  val ipod = shell.ipod
  val settings = shell.settings
  val ready = settings != null

  fun NativeMenuScope.item(text: String, key: String, shift: Boolean = false, enabled: Boolean = ready, action: () -> Unit) =
    Item(text, shortcut = NativeKeyShortcut(key, shift = shift), enabled = enabled, onClick = action)

  fun NativeMenuScope.check(text: String, key: String, checked: Boolean?, action: () -> Unit) =
    CheckboxItem(text, checked == true, { action() }, enabled = ready, shortcut = NativeKeyShortcut(key))

  Menu("Clickwheel") {
    Item("About Clickwheel", onClick = MacApp::showAbout)
    shell.updates?.let { updates ->
      val version = updates.ready
      Item(if (version != null) "Restart to Update to $version" else "Check for Updates…", enabled = ready) {
        updates.act()
        // Shows what came of it.
        if (version == null) shell.open(Route.Settings)
      }
    }
    Separator()
    item("Settings…", ",") { shell.open(Route.Settings) }
    Separator()
    item("Hide Clickwheel", "h", action = MacApp::hide)
    item("Quit Clickwheel", "q", enabled = true, action = shell::quit)
  }
  Menu("Controls") {
    val hasSong = shell.song != null
    // The window handles the space bar itself, so here it is not a shortcut.
    Item(if (shell.isPlaying) "Pause" else "Play", enabled = ready) { ipod?.playOrShuffle() }
    item("Next Song", NativeKey.RIGHT, enabled = hasSong) { ipod?.press(WheelButton.Next) }
    item("Previous Song", NativeKey.LEFT, enabled = hasSong) { ipod?.press(WheelButton.Previous) }
    Separator()
    item("Volume Up", NativeKey.UP) { ipod?.changeVolume(1) }
    item("Volume Down", NativeKey.DOWN) { ipod?.changeVolume(-1) }
    Separator()
    check("Shuffle", "s", settings?.shuffle) { shell.toggleShuffle() }
    item("Repeat: ${settings?.repeat?.label ?: "Off"}", "r") { ipod?.vm?.update { it.copy(repeat = it.repeat.next()) } }
    Separator()
    item("Shuffle All Songs", "s", shift = true) { ipod?.shuffleAll() }
  }
  Menu("Go") {
    listOf(Route.NowPlaying, Route.Artists, Route.Albums, Route.Songs, Route.Playlists, Route.Other).forEachIndexed { i, route ->
      item(route.title, "${i + 1}") { shell.open(route) }
    }
    Separator()
    item("Home", "0") { shell.open(Route.Main) }
  }
  Menu("Window") {
    check("Square Player", "t", settings?.square) { shell.toggleSquare() }
    check("Keep on Top", "p", settings?.keepOnTop) { ipod?.vm?.update { it.copy(keepOnTop = !it.keepOnTop) } }
    Separator()
    item("Minimize", "m", enabled = shell.visible) { shell.window?.setMinimized(true) }
    item("Close", "w", enabled = shell.visible, action = shell::close)
  }
}

/** The menu of the Dock icon. macOS adds its own items below, and allows no check marks here. */
@Composable
fun DockMenu(shell: Shell) {
  val song = shell.song
  val playing = shell.isPlaying
  val shuffle = shell.settings?.shuffle == true
  LaunchedEffect(song, playing, shuffle) {
    val title = if (song == null) emptyList() else listOf(
      DockMenuItem(1, song.title.short(), enabled = false),
      DockMenuItem(2, song.artist.short(), enabled = false),
      DockMenuItem.separator(3),
    )
    val controls = listOf(
      DockMenuItem(4, if (playing) "Pause" else "Play"),
      DockMenuItem(5, "Next Song", enabled = song != null),
      DockMenuItem(6, "Previous Song", enabled = song != null),
      DockMenuItem.separator(7),
      DockMenuItem(8, if (shuffle) "Turn Shuffle Off" else "Turn Shuffle On"),
    )
    MacOsDockMenu.setDockMenu(title + controls)
    MacOsDockMenu.listener = { id ->
      when (id) {
        4 -> shell.ipod?.playOrShuffle()
        5 -> shell.ipod?.press(WheelButton.Next)
        6 -> shell.ipod?.press(WheelButton.Previous)
        8 -> shell.toggleShuffle()
      }
    }
  }
}

/** Long names would make a menu as wide as the screen. */
internal fun String.short() = if (length <= 40) this else take(39).trimEnd() + "…"
