package com.programmersbox.clickwheel.desktop

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmersbox.clickwheel.ui.Glyph

enum class ButtonStyle {
  Mac, Windows, Linux;

  companion object {
    val current = System.getProperty("os.name").lowercase().let {
      if (it.startsWith("mac")) Mac else if (it.startsWith("windows")) Windows else Linux
    }
  }
}

private enum class Sign(val label: String) { Close("Close"), Minimize("Minimize"), ToSquare("Square player"), ToTall("Tall player") }

/**
 * Close, minimize, and change shape, looking and ordered as each system does it.
 *
 * @param ink must show up against the body.
 * @param square the shape the player has now. The button shows the other one.
 */
@Composable
fun WindowButtons(
  style: ButtonStyle,
  ink: Color,
  square: Boolean,
  onMinimize: () -> Unit,
  onResize: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(modifier, Arrangement.spacedBy(if (style == ButtonStyle.Windows) 2.dp else 0.dp)) {
    val close = @Composable { WindowButton(style, Sign.Close, ink, onClose) }
    val minimize = @Composable { WindowButton(style, Sign.Minimize, ink, onMinimize) }
    val resize = @Composable { WindowButton(style, if (square) Sign.ToTall else Sign.ToSquare, ink, onResize) }
    if (style == ButtonStyle.Mac) { close(); minimize(); resize() } else { minimize(); resize(); close() }
  }
}

/** Keeps the player above other windows. The pin leans while it is out and stands up straight while it is in. */
@Composable
fun PinButton(style: ButtonStyle, ink: Color, pinned: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
  val pointer = remember { MutableInteractionSource() }
  val hovered by pointer.collectIsHoveredAsState()
  val lean by animateFloatAsState(if (pinned) 0f else 45f, spring(0.5f, 500f), label = "pin")
  Box(
    modifier
      .size(if (style == ButtonStyle.Windows) 26.dp else 22.dp)
      .background(ink.copy(alpha = if (hovered) 0.16f else 0f), RoundedCornerShape(6.dp))
      .hoverable(pointer)
      .toggleable(pinned, pointer, indication = null, role = Role.Switch) { onClick() }
      .semantics { contentDescription = "Keep on top" },
    Alignment.Center,
  ) {
    Glyph(PIN, ink.copy(alpha = if (pinned || hovered) 1f else 0.7f), Modifier.size(15.dp).graphicsLayer { rotationZ = lean })
  }
}

private const val PIN = "M7 2h10v2.500l-1.500 1V11l3.500 3v2.200h-5.900V22L12 23.500 10.900 22v-5.800H5V14l3.500-3V5.500L7 4.500z"

@Composable
private fun WindowButton(style: ButtonStyle, sign: Sign, ink: Color, onClick: () -> Unit) {
  val isClose = sign == Sign.Close
  val pointer = remember { MutableInteractionSource() }
  val hovered by pointer.collectIsHoveredAsState()
  Canvas(
    // The whole square reacts, also where the drawn button is smaller.
    Modifier
      .size(if (style == ButtonStyle.Windows) 34.dp else 22.dp, if (style == ButtonStyle.Windows) 26.dp else 22.dp)
      .hoverable(pointer)
      .clickable(pointer, indication = null, role = Role.Button, onClick = onClick)
      .semantics { contentDescription = sign.label },
  ) {
    when (style) {
      ButtonStyle.Mac -> {
        drawCircle(Color(when (sign) { Sign.Close -> 0xFFFF5F57; Sign.Minimize -> 0xFFFEBC2E; else -> 0xFF28C840 }), 6.dp.toPx())
        drawCircle(Color(0x33000000), 6.dp.toPx(), style = Stroke(0.5.dp.toPx()))
        if (hovered) draw(sign, Color(0x99000000), 2.6.dp.toPx(), 1.2.dp.toPx())
      }
      ButtonStyle.Windows -> {
        val back = if (hovered && isClose) Color(0xFFC42B1C) else if (hovered) ink.copy(alpha = 0.14f) else Color.Transparent
        drawRoundRect(back, cornerRadius = CornerRadius(6.dp.toPx()))
        draw(sign, if (hovered && isClose) Color.White else ink, 4.5.dp.toPx(), 1.dp.toPx())
      }
      ButtonStyle.Linux -> {
        drawCircle(ink.copy(alpha = if (hovered) 0.28f else 0.16f), 10.dp.toPx())
        draw(sign, ink, 3.5.dp.toPx(), 1.4.dp.toPx())
      }
    }
  }
}

private fun DrawScope.draw(sign: Sign, color: Color, reach: Float, width: Float) {
  fun outline(x: Float, y: Float) = drawRect(color, center - Offset(x, y), Size(x * 2, y * 2), style = Stroke(width))
  when (sign) {
    Sign.Close -> {
      drawLine(color, center + Offset(-reach, -reach), center + Offset(reach, reach), width)
      drawLine(color, center + Offset(reach, -reach), center + Offset(-reach, reach), width)
    }
    Sign.Minimize -> drawLine(color, center + Offset(-reach, 0f), center + Offset(reach, 0f), width)
    Sign.ToSquare -> outline(reach * 0.9f, reach * 0.9f)
    Sign.ToTall -> outline(reach * 0.6f, reach * 1.1f)
  }
}
