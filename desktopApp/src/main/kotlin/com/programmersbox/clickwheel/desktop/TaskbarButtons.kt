package com.programmersbox.clickwheel.desktop

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.vector.PathParser
import com.programmersbox.clickwheel.ui.Glyphs
import com.programmersbox.clickwheel.wheel.WheelButton
import dev.nucleusframework.launcher.windows.TaskbarIconSource
import dev.nucleusframework.launcher.windows.ThumbnailToolbarButton
import dev.nucleusframework.launcher.windows.WindowsThumbnailToolbar
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import org.jetbrains.skia.Image

/** Previous, play and next below the preview that Windows shows above the taskbar. */
@Composable
fun TaskbarButtons(shell: Shell) {
  val ink = if (isSystemInDarkTheme()) Color.White else Color.Black
  val icons = remember(ink) {
    listOf(Glyphs.previous, Glyphs.play, Glyphs.pause, Glyphs.next).associateWith { glyph ->
      TaskbarIconSource.FromFile(iconFile(glyph, ink).path)
    }
  }
  val hasSong = shell.song != null
  val buttons = listOf(
    ThumbnailToolbarButton(0, "Previous", icons[Glyphs.previous], enabled = hasSong),
    if (shell.isPlaying) ThumbnailToolbarButton(1, "Pause", icons[Glyphs.pause])
    else ThumbnailToolbarButton(1, "Play", icons[Glyphs.play], enabled = shell.ipod != null),
    ThumbnailToolbarButton(2, "Next", icons[Glyphs.next], enabled = hasSong),
  )
  val handle = shell.window?.unsafe?.taoWindow?.nativeHandle ?: return
  val visible = shell.visible
  LaunchedEffect(handle, visible) {
    if (!visible) return@LaunchedEffect
    // Windows makes a new taskbar button each time the window appears, and needs a moment for it.
    delay(500.milliseconds)
    WindowsThumbnailToolbar.setButtons(handle, buttons) { id ->
      when (id) {
        0 -> shell.ipod?.press(WheelButton.Previous)
        1 -> shell.ipod?.playOrShuffle()
        2 -> shell.ipod?.press(WheelButton.Next)
      }
    }
  }
  LaunchedEffect(handle, buttons) { WindowsThumbnailToolbar.updateButtons(handle, buttons) }
}

private const val IconSize = 32

/** Draws a glyph into an .ico file, the only kind the taskbar takes. */
internal fun iconFile(glyph: String, color: Color): File {
  val image = ImageBitmap(IconSize, IconSize)
  Canvas(image).apply {
    scale(IconSize / 24f)
    drawPath(PathParser().parsePathString(glyph).toPath(), Paint().also { it.color = color })
  }
  val png = Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData()!!.bytes
  // A list of one picture: its size, one color plane, 32 bits per pixel, and where its data starts.
  val header = ByteBuffer.allocate(22).order(ByteOrder.LITTLE_ENDIAN)
    .putShort(0).putShort(1).putShort(1)
    .put(IconSize.toByte()).put(IconSize.toByte()).putShort(0).putShort(1).putShort(32).putInt(png.size).putInt(22)
  return File.createTempFile("clickwheel", ".ico").apply {
    deleteOnExit()
    writeBytes(header.array() + png)
  }
}
