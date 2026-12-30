package com.programmersbox.clickwheel.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

enum class ButtonStyle {
  Mac, Windows, Linux;

  companion object {
    val current = System.getProperty("os.name").lowercase().let {
      if (it.startsWith("mac")) Mac else if (it.startsWith("windows")) Windows else Linux
    }
  }
}

/** Close and minimize, looking and ordered as each system does it. [ink] must show up against the body. */
@Composable
fun WindowButtons(style: ButtonStyle, ink: Color, onMinimize: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
  Row(modifier, Arrangement.spacedBy(if (style == ButtonStyle.Windows) 2.dp else 0.dp)) {
    val close = @Composable { WindowButton(style, isClose = true, ink, onClose) }
    val minimize = @Composable { WindowButton(style, isClose = false, ink, onMinimize) }
    if (style == ButtonStyle.Mac) { close(); minimize() } else { minimize(); close() }
  }
}

@Composable
private fun WindowButton(style: ButtonStyle, isClose: Boolean, ink: Color, onClick: () -> Unit) {
  val pointer = remember { MutableInteractionSource() }
  val hovered by pointer.collectIsHoveredAsState()
  Canvas(
    // The whole square reacts, also where the drawn button is smaller.
    Modifier
      .size(if (style == ButtonStyle.Windows) 34.dp else 22.dp, if (style == ButtonStyle.Windows) 26.dp else 22.dp)
      .hoverable(pointer)
      .clickable(pointer, indication = null, role = Role.Button, onClick = onClick)
      .semantics { contentDescription = if (isClose) "Close" else "Minimize" },
  ) {
    when (style) {
      ButtonStyle.Mac -> {
        drawCircle(if (isClose) Color(0xFFFF5F57) else Color(0xFFFEBC2E), 6.dp.toPx())
        drawCircle(Color(0x33000000), 6.dp.toPx(), style = Stroke(0.5.dp.toPx()))
        if (hovered) sign(isClose, Color(0x99000000), 2.6.dp.toPx(), 1.2.dp.toPx())
      }
      ButtonStyle.Windows -> {
        val back = if (hovered && isClose) Color(0xFFC42B1C) else if (hovered) ink.copy(alpha = 0.14f) else Color.Transparent
        drawRoundRect(back, cornerRadius = CornerRadius(6.dp.toPx()))
        sign(isClose, if (hovered && isClose) Color.White else ink, 4.5.dp.toPx(), 1.dp.toPx())
      }
      ButtonStyle.Linux -> {
        drawCircle(ink.copy(alpha = if (hovered) 0.28f else 0.16f), 10.dp.toPx())
        sign(isClose, ink, 3.5.dp.toPx(), 1.4.dp.toPx())
      }
    }
  }
}

private fun DrawScope.sign(isClose: Boolean, color: Color, reach: Float, width: Float) {
  if (isClose) {
    drawLine(color, center + Offset(-reach, -reach), center + Offset(reach, reach), width)
    drawLine(color, center + Offset(reach, -reach), center + Offset(-reach, reach), width)
  } else {
    drawLine(color, center + Offset(-reach, 0f), center + Offset(reach, 0f), width)
  }
}
