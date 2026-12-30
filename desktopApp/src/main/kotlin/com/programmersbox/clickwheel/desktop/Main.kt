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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import dev.nucleusframework.application.NucleusWindow
import dev.nucleusframework.application.nucleusApplication
import dev.nucleusframework.window.WindowDoubleClickAction
import dev.nucleusframework.window.windowDragArea
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

private val TallPlayer = DpSize(SquarePlayer.width, 706.dp)

/** The window is see-through and has no frame, so only the player itself shows. */
fun main() = nucleusApplication {
  val desktop = remember { DesktopDevice() }
  val icon = remember {
    val bytes = DesktopDevice::class.java.getResourceAsStream("/icon.png")!!.readBytes()
    BitmapPainter(bytes.decodeToImageBitmap())
  }
  var state by remember { mutableStateOf<IpodState?>(null) }
  val quit = {
    desktop.close()
    exitApplication()
  }
  val size = rememberWindowState(size = TallPlayer, position = WindowPosition(Alignment.Center))
  DecoratedWindow(
    onCloseRequest = quit,
    state = size,
    title = "Clickwheel",
    icon = icon,
    resizable = false,
    maximizable = false,
    undecorated = true,
    transparent = true,
    alwaysOnTop = state?.vm?.settings?.keepOnTop == true,
    // Wayland does not let a window keep itself on top.
    forceX11 = true,
    onPreviewKeyEvent = { event -> state?.let { handleKey(it, event, quit) } ?: false },
  ) {
    val vm = viewModel { IpodViewModel(desktop.device) }
    val ipod = rememberIpodState(vm)
    val window = nucleusWindow
    SideEffect { state = ipod }
    LaunchedEffect(window) {
      desktop.onWindowRequest(show = { window.setMinimized(false); window.toFront() }, quit = quit)
    }
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(focused) { if (focused) desktop.checkForMusic() }
    Player(ipod, size, window, quit)
  }
}

@Composable
private fun Player(state: IpodState, size: WindowState, window: NucleusWindow, onClose: () -> Unit) {
  val pointer = remember { MutableInteractionSource() }
  val hovered by pointer.collectIsHoveredAsState()
  val buttons by animateFloatAsState(if (hovered) 1f else 0f, tween(180), label = "buttons")
  val settings = state.vm.settings ?: return
  val dark = if (settings.appearance == Appearance.System) isSystemInDarkTheme() else settings.appearance == Appearance.Dark
  val darkBody = (state.vm.previewTheme ?: settings.theme).isDarkBody(dark)

  val shape = remember { PlayerShape(settings.square) }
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
      .turning(shape)
      .hoverable(pointer)
      .edgeLight(shape, darkBody),
  ) {
    IpodScreen(state, shape, topRoom = 14.dp, metal = Modifier.windowDragArea(doubleClickAction = WindowDoubleClickAction.None))
    val style = ButtonStyle.current
    WindowButtons(
      style,
      ink = inkOn(darkBody),
      square = shape.square,
      onMinimize = { window.setMinimized(true) },
      onResize = { if (!shape.turning) state.vm.update { it.copy(square = !it.square) } },
      onClose = onClose,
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

private fun handleKey(state: IpodState, event: KeyEvent, onClose: () -> Unit): Boolean {
  if (event.type != KeyEventType.KeyDown) return false
  when (event.key) {
    Key.DirectionDown -> state.scroll(1, 0f)
    Key.DirectionUp -> state.scroll(-1, 0f)
    Key.Enter, Key.NumPadEnter -> state.select()
    Key.Escape, Key.Backspace -> state.press(WheelButton.Menu)
    Key.Spacebar -> state.press(WheelButton.PlayPause)
    Key.DirectionRight -> state.press(WheelButton.Next)
    Key.DirectionLeft -> state.press(WheelButton.Previous)
    Key.W -> if (event.isMetaPressed) onClose() else return false
    else -> return false
  }
  return true
}
