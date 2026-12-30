package com.programmersbox.clickwheel.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.programmersbox.clickwheel.DesktopDevice
import com.programmersbox.clickwheel.IpodState
import com.programmersbox.clickwheel.IpodViewModel
import com.programmersbox.clickwheel.rememberIpodState
import com.programmersbox.clickwheel.ui.IpodScreen
import com.programmersbox.clickwheel.wheel.WheelButton
import java.awt.GraphicsEnvironment

private val WindowWidth = 360.dp
private val WindowHeight = 740.dp

fun main() = application {
  val desktop = remember { DesktopDevice() }
  val icon = remember {
    val bytes = Thread.currentThread().contextClassLoader.getResourceAsStream("icon.png")!!.readBytes()
    BitmapPainter(bytes.decodeToImageBitmap())
  }
  // Small laptop screens cannot fit the full height; the player then draws itself a little smaller.
  val screen = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds.height.dp
  val windowState = rememberWindowState(
    size = DpSize(WindowWidth, minOf(WindowHeight, screen)),
    position = WindowPosition(Alignment.Center),
  )
  var state: IpodState? = null
  Window(
    onCloseRequest = ::exitApplication,
    state = windowState,
    title = "Clickwheel",
    icon = icon,
    resizable = false,
    onPreviewKeyEvent = { event -> state?.let { handleKey(it, event) } ?: false },
  ) {
    val vm = viewModel { IpodViewModel(desktop.device) }
    val ipod = rememberIpodState(vm)
    state = ipod
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(focused) { if (focused) desktop.checkForMusic() }
    IpodScreen(ipod)
  }
}

private fun handleKey(state: IpodState, event: KeyEvent): Boolean {
  if (event.type != KeyEventType.KeyDown) return false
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
