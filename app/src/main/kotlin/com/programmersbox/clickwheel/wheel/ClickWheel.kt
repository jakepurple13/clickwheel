package com.programmersbox.clickwheel.wheel

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmersbox.clickwheel.ui.Glyph
import com.programmersbox.clickwheel.ui.Glyphs
import com.programmersbox.clickwheel.ui.Label
import com.programmersbox.clickwheel.ui.LocalPalette

/**
 * @param onScroll receives whole steps and the turning speed, and returns whether anything moved.
 * @param onHold returns whether holding the middle button did something.
 * @param selectedLabel the current row, read out by screen readers.
 */
@Composable
fun ClickWheel(
  bodyColor: Color,
  feedback: Feedback,
  selectedLabel: String,
  onScroll: (steps: Int, speed: Float) -> Boolean,
  onPress: (WheelButton) -> Unit,
  onSelect: () -> Unit,
  onHold: () -> Boolean,
  modifier: Modifier = Modifier,
) {
  val palette = LocalPalette.current
  // Deep body colors would barely show against a dark wheel.
  val glowColor by rememberUpdatedState(if (bodyColor.luminance() < 0.12f) Color(0xFF78B9FF) else bodyColor)
  val scroll by rememberUpdatedState(onScroll)
  val press by rememberUpdatedState(onPress)
  val tracker = remember { WheelTracker() }
  var finger by remember { mutableStateOf(Offset.Zero) }
  var touching by remember { mutableStateOf(false) }
  var pressed by remember { mutableStateOf<WheelButton?>(null) }

  val glow by animateFloatAsState(if (touching) 1f else 0f, tween(if (touching) 60 else 400), label = "glow")
  val tilt = spring<Float>(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)
  val tiltX by animateFloatAsState(
    when (pressed) { WheelButton.Menu -> 9f; WheelButton.PlayPause -> -9f; else -> 0f }, tilt, label = "tiltX",
  )
  val tiltY by animateFloatAsState(
    when (pressed) { WheelButton.Next -> 9f; WheelButton.Previous -> -9f; else -> 0f }, tilt, label = "tiltY",
  )

  Box(
    modifier
      .size(WheelSize)
      .graphicsLayer {
        rotationX = tiltX
        rotationY = tiltY
        cameraDistance = 14f * density
      }
      .clip(CircleShape)
      .background(Brush.verticalGradient(palette.wheel.toList()))
      .border(1.dp, palette.wheelEdge, CircleShape)
      .drawBehind {
        if (glow > 0f) {
          val radius = 65.dp.toPx()
          drawCircle(
            Brush.radialGradient(listOf(glowColor.copy(alpha = 0.6f * glow), Color.Transparent), finger, radius),
            radius, finger,
          )
        }
      }
      .pointerInput(Unit) {
        val center = Offset(size.width / 2f, size.height / 2f)
        awaitEachGesture {
          val down = awaitFirstDown()
          val start = down.position - center
          if (start.getDistance() > center.x) return@awaitEachGesture
          tracker.down(start.x, start.y, down.uptimeMillis)
          finger = down.position
          touching = true
          pressed = WheelTracker.buttonAt(start.x, start.y)
          try {
            while (true) {
              val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
              if (!change.pressed) {
                tracker.up()?.let {
                  feedback.press()
                  press(it)
                }
                change.consume()
                break
              }
              if (change.positionChange() != Offset.Zero) {
                val at = change.position - center
                finger = change.position
                val steps = tracker.move(at.x, at.y, change.uptimeMillis)
                if (steps != 0) {
                  pressed = null
                  if (scroll(steps, tracker.speed)) feedback.tick()
                }
                change.consume()
              }
            }
          } finally {
            touching = false
            pressed = null
          }
        }
      },
  ) {
    WheelKey("Menu, go back", { press(WheelButton.Menu) }, Modifier.align(Alignment.TopCenter).offset(y = 8.dp)) {
      Label("MENU", 15.sp, palette.wheelLabel)
    }
    WheelKey("Previous song", { press(WheelButton.Previous) }, Modifier.align(Alignment.CenterStart).offset(x = 3.dp)) {
      Glyph(Glyphs.previous, palette.wheelLabel, Modifier.size(26.dp))
    }
    WheelKey("Next song", { press(WheelButton.Next) }, Modifier.align(Alignment.CenterEnd).offset(x = (-3).dp)) {
      Glyph(Glyphs.next, palette.wheelLabel, Modifier.size(26.dp))
    }
    WheelKey("Play or pause", { press(WheelButton.PlayPause) }, Modifier.align(Alignment.BottomCenter).offset(y = (-8).dp)) {
      Glyph(Glyphs.playPause, palette.wheelLabel, Modifier.size(26.dp))
    }
    CenterButton(bodyColor, feedback, selectedLabel, { scroll(it, 0f) }, onSelect, onHold, Modifier.align(Alignment.Center))
  }
}

val WheelSize: Dp = 288.dp

/** Touches are handled by the wheel itself; this adds the label and an action for screen readers. */
@Composable
private fun WheelKey(description: String, action: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
  Box(
    modifier.size(76.dp, 56.dp).semantics(mergeDescendants = true) {
      role = Role.Button
      contentDescription = description
      onClick { action(); true }
    },
    Alignment.Center,
  ) { content() }
}

@Composable
private fun CenterButton(
  bodyColor: Color,
  feedback: Feedback,
  selectedLabel: String,
  onStep: (Int) -> Boolean,
  onSelect: () -> Unit,
  onHold: () -> Boolean,
  modifier: Modifier,
) {
  val select by rememberUpdatedState(onSelect)
  val hold by rememberUpdatedState(onHold)
  val step by rememberUpdatedState(onStep)
  var down by remember { mutableStateOf(false) }
  val scale by animateFloatAsState(if (down) 0.92f else 1f, spring(0.4f, Spring.StiffnessMedium), label = "center")
  Box(
    modifier
      .size(98.dp)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .clip(CircleShape)
      .background(bodyColor)
      .background(Brush.verticalGradient(LocalPalette.current.center.toList()))
      .border(1.dp, LocalPalette.current.centerEdge, CircleShape)
      .pointerInput(Unit) {
        awaitEachGesture {
          awaitFirstDown().consume()
          down = true
          try {
            val up = try {
              withTimeout(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() }
            } catch (_: PointerEventTimeoutCancellationException) {
              if (hold()) {
                feedback.confirm()
                waitForUpOrCancellation()?.consume()
                return@awaitEachGesture
              }
              waitForUpOrCancellation()
            }
            if (up != null) {
              up.consume()
              feedback.press()
              select()
            }
          } finally {
            down = false
          }
        }
      }
      .semantics {
        role = Role.Button
        contentDescription = "Select"
        stateDescription = selectedLabel
        onClick { select(); true }
        customActions = listOf(
          CustomAccessibilityAction("Next row") { step(1) },
          CustomAccessibilityAction("Previous row") { step(-1) },
          CustomAccessibilityAction("Add to On-The-Go") { hold() },
        )
      },
  )
}
