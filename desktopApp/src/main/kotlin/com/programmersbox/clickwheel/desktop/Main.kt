package com.programmersbox.clickwheel.desktop

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.rememberWindowState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.programmersbox.clickwheel.DesktopDevice
import com.programmersbox.clickwheel.IpodState
import com.programmersbox.clickwheel.IpodViewModel
import com.programmersbox.clickwheel.model.Appearance
import com.programmersbox.clickwheel.rememberIpodState
import com.programmersbox.clickwheel.ui.IpodScreen
import com.programmersbox.clickwheel.ui.PlayerShape
import com.programmersbox.clickwheel.ui.SquarePlayer
import com.programmersbox.clickwheel.ui.isDarkBody
import com.programmersbox.clickwheel.wheel.WheelButton
import dev.nucleusframework.application.DecoratedWindow
import dev.nucleusframework.application.SingleInstanceRestoreEffect
import dev.nucleusframework.application.nucleusApplication
import dev.nucleusframework.window.WindowDoubleClickAction
import dev.nucleusframework.window.windowDragArea
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

private val TallPlayer = DpSize(SquarePlayer.width, 706.dp)

/** Set by the launcher that jpackage builds, so not when run from Gradle. */
private val isInstalled = System.getProperty("jpackage.app-path") != null

/** A player with its own data folder may run beside the normal one. Otherwise opening it again shows the open one. */
private val hasOwnData = System.getenv("CLICKWHEEL_DATA") != null

/** The window is see-through and has no frame, so only the player itself shows. */
fun main(args: Array<String>) {
  // Lets the build check that an installer carries everything the app needs to start.
  if ("--version" in args) return println(System.getProperty("clickwheel.version"))
  run(args)
}

private fun run(args: Array<String>) = nucleusApplication(args, enableSingleInstance = isInstalled && !hasOwnData) {
  val updates = remember { Updates.orNull() }
  val desktop = remember { DesktopDevice(updates).also { updates?.beforeRestart = it::close } }
  val icon = remember {
    val bytes = DesktopDevice::class.java.getResourceAsStream("/icon.png")!!.readBytes()
    BitmapPainter(bytes.decodeToImageBitmap())
  }
  val shell = remember { Shell(desktop, updates, ::exitApplication) }
  val size = rememberWindowState(size = TallPlayer, position = WindowPosition(Alignment.Center))
  DecoratedWindow(
    onCloseRequest = { if (isQuitting) shell.leave() else shell.close() },
    state = size,
    visible = shell.visible,
    title = "Clickwheel",
    icon = icon,
    resizable = false,
    maximizable = false,
    undecorated = true,
    transparent = true,
    alwaysOnTop = shell.settings?.keepOnTop == true,
    // Wayland does not let a window keep itself on top.
    forceX11 = true,
    onPreviewKeyEvent = { event -> shell.ipod?.let { handleKey(it, event) } ?: false },
  ) {
    val vm = viewModel { IpodViewModel(desktop.device) }
    val ipod = rememberIpodState(vm)
    val window = nucleusWindow
    val frames = rememberCoroutineScope()
    LaunchedEffect(ipod, window) {
      shell.attach(ipod, window, frames)
      desktop.onWindowRequest(show = shell::open, quit = shell::quit)
      if (ButtonStyle.current == ButtonStyle.Mac) MacApp.onReopen(shell::open)
      snapshotFlow { vm.settings }.first { it != null }
      shell.turnOn()
    }
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(focused) { if (focused) desktop.checkForMusic() }
    Player(ipod, size, shell)
  }
  SingleInstanceRestoreEffect(shell::open)
  TrayPlayer(shell)
  when (ButtonStyle.current) {
    ButtonStyle.Mac -> {
      MacMenuBar(shell)
      DockMenu(shell)
    }
    ButtonStyle.Windows -> TaskbarButtons(shell)
    ButtonStyle.Linux -> Unit
  }
}

@Composable
private fun Player(state: IpodState, size: WindowState, shell: Shell) {
  val pointer = remember { MutableInteractionSource() }
  val hovered by pointer.collectIsHoveredAsState()
  val buttons by animateFloatAsState(if (hovered) 1f else 0f, tween(180), label = "buttons")
  val settings = state.vm.settings ?: return
  val dark = if (settings.appearance == Appearance.System) isSystemInDarkTheme() else settings.appearance == Appearance.Dark
  val darkBody = (state.vm.previewTheme ?: settings.theme).isDarkBody(dark)

  val shape = remember { PlayerShape(settings.square).also { shell.shape = it } }
  val room = LocalWindowInfo.current
  LaunchedEffect(settings.square) {
    if (settings.square) {
      shape.turnTo(true)
      size.size = SquarePlayer
    } else {
      // The tall player needs its room before it starts to unfold.
      size.size = TallPlayer
      withTimeoutOrNull(500) { snapshotFlow { room.containerDpSize.height }.first { it > SquarePlayer.height + 1.dp } }
      shape.turnTo(false)
    }
  }

  // The player always has its tall size and is cut off below, so a changing window cannot move anything in it.
  Box(
    Modifier
      .wrapContentSize(Alignment.TopStart, unbounded = true)
      .size(TallPlayer)
      .turning(shape, state.vm.power)
      .hoverable(pointer)
      .edgeLight(shape, darkBody),
  ) {
    IpodScreen(state, shape, topRoom = 14.dp, metal = Modifier.windowDragArea(doubleClickAction = WindowDoubleClickAction.None))
    val style = ButtonStyle.current
    WindowButtons(
      style,
      ink = inkOn(darkBody),
      square = shape.square,
      onMinimize = { shell.window?.setMinimized(true) },
      onResize = shell::toggleSquare,
      onClose = shell::close,
      modifier = Modifier
        .align(if (style == ButtonStyle.Mac) Alignment.TopStart else Alignment.TopEnd)
        .padding(horizontal = 20.dp, vertical = 5.dp)
        .alpha(buttons),
    )
    val pinned = settings.keepOnTop
    PinButton(
      style, inkOn(darkBody), pinned,
      onClick = { state.vm.update { it.copy(keepOnTop = !it.keepOnTop) } },
      // A pin that is in stays visible, so it is clear why the player covers other windows.
      modifier = Modifier
        .align(if (style == ButtonStyle.Mac) Alignment.TopEnd else Alignment.TopStart)
        .padding(horizontal = 20.dp, vertical = 5.dp)
        .alpha(if (pinned) 1f else buttons),
    )
    if (shape.showsBack) SteelBack(shape, dark)
  }
}

private fun inkOn(darkBody: Boolean) = Color(if (darkBody) 0xFFF3F5F7 else 0xFF15181C)

private fun handleKey(state: IpodState, event: KeyEvent): Boolean {
  // Together with Command these keys belong to the menus.
  if (event.type != KeyEventType.KeyDown || event.isMetaPressed) return false
  state.vm.power.skipStart()
  when (event.key) {
    Key.DirectionDown -> state.scroll(1, 0f)
    Key.DirectionUp -> state.scroll(-1, 0f)
    Key.Enter, Key.NumPadEnter -> state.select()
    Key.Escape, Key.Backspace -> state.press(WheelButton.Menu)
    Key.Spacebar -> state.press(WheelButton.PlayPause)
    Key.DirectionRight -> state.press(WheelButton.Next)
    Key.DirectionLeft -> state.press(WheelButton.Previous)
    else -> return false
  }
  return true
}
