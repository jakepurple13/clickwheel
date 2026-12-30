package com.programmersbox.clickwheel.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import com.programmersbox.clickwheel.ui.MiniPlayer
import com.programmersbox.clickwheel.ui.MiniPlayerSize
import com.programmersbox.clickwheel.wheel.WheelButton
import dev.nucleusframework.application.DecoratedWindow
import dev.nucleusframework.application.NucleusApplicationScope
import dev.nucleusframework.core.runtime.NucleusUiThread
import dev.nucleusframework.tray.InternalNucleusTrayApi
import dev.nucleusframework.tray.Tray
import dev.nucleusframework.tray.app.TrayApp
import dev.nucleusframework.tray.app.rememberTrayAppState
import dev.nucleusframework.tray.internal.MacTrayInitializer
import dev.nucleusframework.tray.menu.TrayMenuBuilder
import dev.nucleusframework.window.tao.TaoMonitors
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private val PlayerIcon = ImageVector.Builder("player", 24.dp, 24.dp, 24f, 24f).addPath(
  addPathNodes(
    "M8 0.5h8a3 3 0 0 1 3 3v17a3 3 0 0 1-3 3H8a3 3 0 0 1-3-3v-17a3 3 0 0 1 3-3zM7.200 3v7h9.600V3z" +
      "M12 12a4.700 4.700 0 1 0 0 9.400 4.700 4.700 0 0 0 0-9.400zM12 14.900a1.800 1.800 0 1 1 0 3.600 1.800 1.800 0 0 1 0-3.600z",
  ),
  PathFillType.EvenOdd,
  fill = SolidColor(Color.Black),
).build()

/** The icon by the clock. A click opens the small player, a right click a menu. */
@Composable
fun NucleusApplicationScope.TrayPlayer(shell: Shell) {
  val menu: TrayMenuBuilder.() -> Unit = remember(shell) {
    {
      val song = shell.song
      if (song != null) {
        Item(song.title.short(), isEnabled = false)
        Item(song.artist.short(), isEnabled = false)
        Divider()
      }
      Item(if (shell.isPlaying) "Pause" else "Play") { shell.ipod?.playOrShuffle() }
      Item("Next Song", isEnabled = song != null) { shell.ipod?.press(WheelButton.Next) }
      Item("Previous Song", isEnabled = song != null) { shell.ipod?.press(WheelButton.Previous) }
      Divider()
      CheckableItem("Shuffle", shell.settings?.shuffle == true, { shell.toggleShuffle() })
      Divider()
      shell.updates?.ready?.let { Item("Restart to Update to $it") { shell.updates.act() } }
      Item("Show Player") { shell.open() }
      Item("Quit Clickwheel") { shell.quit() }
    }
  }
  if (ButtonStyle.current == ButtonStyle.Mac) return MacTray(shell, menu)

  val popup = rememberTrayAppState(MiniPlayerSize)
  val shown by popup.isVisible.collectAsState()
  TrayApp(
    icon = PlayerIcon,
    tooltip = "Clickwheel",
    state = popup,
    windowSize = MiniPlayerSize,
    // The small player already keeps its distance with the room for its shadow.
    verticalOffset = 0,
    menu = menu,
  ) {
    shell.ipod?.let { ipod ->
      MiniPlayer(ipod, shown, onOpen = { popup.hide(); shell.open() })
    }
  }
}

/**
 * The same for macOS, where every screen has its own menu bar. [TrayApp] only knows the main screen: for an icon on
 * a screen to its left it waits three seconds, and then opens the popup on the wrong one.
 */
@Composable
private fun NucleusApplicationScope.MacTray(shell: Shell, menu: TrayMenuBuilder.() -> Unit) {
  val place = rememberWindowState(size = MiniPlayerSize)
  var shown by remember { mutableStateOf(false) }
  var hiddenAt by remember { mutableStateOf<TimeMark?>(null) }
  val hide = {
    if (shown) hiddenAt = TimeSource.Monotonic.markNow()
    shown = false
  }
  Tray(
    icon = PlayerIcon,
    tooltip = "Clickwheel",
    primaryAction = {
      NucleusUiThread.post {
        // Clicking the icon of an open popup first takes the focus from it, which already hides it.
        val justHidden = hiddenAt?.let { it.elapsedNow() < 300.milliseconds } == true
        if (shown) hide() else if (!justHidden) {
          belowIcon()?.let { place.position = it }
          shown = true
        }
      }
    },
    menuContent = menu,
  )
  DecoratedWindow(
    onCloseRequest = hide,
    state = place,
    visible = shown,
    title = "Clickwheel",
    resizable = false,
    undecorated = true,
    transparent = true,
    alwaysOnTop = true,
    visibleOnAllWorkspaces = true,
  ) {
    val window = nucleusWindow
    LaunchedEffect(shown) {
      if (shown) {
        window.toFront()
        window.requestFocus()
      }
    }
    LaunchedEffect(window) {
      var hadFocus = false
      window.focusFlow.collect { focused ->
        if (hadFocus && !focused) hide()
        hadFocus = focused
      }
    }
    shell.ipod?.let { ipod ->
      MiniPlayer(ipod, shown, onOpen = { hide(); shell.open() })
    }
  }
}

/** Centered below the icon, on the screen that shows it. */
@OptIn(InternalNucleusTrayApi::class)
private fun belowIcon(): WindowPosition? {
  val icon = IntArray(2)
  if (!MacTrayInitializer.statusItemPosition(icon)) return null
  val screens = TaoMonitors.all().map { it.workAreaDp() }
  val screen = screens.firstOrNull { icon[0].dp in it.left..it.right } ?: return null
  val left = (icon[0].dp - MiniPlayerSize.width / 2).coerceIn(screen.left, screen.right - MiniPlayerSize.width)
  return WindowPosition(left, screen.top)
}
