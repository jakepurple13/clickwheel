package com.programmersbox.clickwheel.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.width
import androidx.compose.ui.util.lerp
import com.programmersbox.clickwheel.IpodState
import com.programmersbox.clickwheel.model.Appearance
import com.programmersbox.clickwheel.nav.Route
import com.programmersbox.clickwheel.wheel.ClickWheel
import com.programmersbox.clickwheel.wheel.WheelSize
import com.programmersbox.clickwheel.wheel.WheelTouchSize
import com.programmersbox.clickwheel.wheel.rememberFeedback
import kotlin.math.hypot

/** The square player as a desktop window, and where its display sits. The tall one has the same width. */
val SquarePlayer = DpSize(360.dp, 366.dp)
private val SquareWindowDisplay = DpRect(19.dp, 28.dp, 341.dp, 347.dp)

/** Touch screens are drawn for a display this wide. */
private const val SquareDesign = 320f

/** The size of the wheel when it has shrunk to the play button. */
private const val SmallWheel = 0.13f

/** The design is drawn for a 330 wide face and scaled as a whole to fit the phone. */
internal const val DesignWidth = 330f
internal const val DesignHeight = 640f

/** How far two fingers move on a trackpad for one step of the wheel. */
private val TrackpadStep = 10.dp

/**
 * The whole player.
 *
 * @param window the shape chosen for a desktop window, or null to choose by the room there is.
 * @param topRoom kept free above the display, for a window's buttons.
 * @param metal applied to the body behind the display and wheel, so a window can be dragged by it.
 */
@Composable
fun IpodScreen(state: IpodState, window: PlayerShape? = null, topRoom: Dp = 0.dp, metal: Modifier = Modifier) {
  val settings = state.vm.settings ?: return
  val feedback = rememberFeedback { state.vm.settings }
  val dark = when (settings.appearance) {
    Appearance.System -> isSystemInDarkTheme()
    Appearance.Light -> false
    Appearance.Dark -> true
  }
  val theme = state.vm.previewTheme ?: settings.theme
  val color = theme.color(dark)
  val palette = animatedPalette(theme, dark)
  val power = state.vm.power
  // A window turns itself on and off.
  if (window == null) LaunchedEffect(power) { power.turnOn() }

  BoxWithConstraints(
    Modifier.fillMaxSize().then(if (window == null) Modifier.turningOn(power) else Modifier).pointerInput(power) {
      awaitPointerEventScope {
        while (true) if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) power.skipStart()
      }
    }.pointerInput(state, window) {
      // A mouse wheel or trackpad turns the click wheel.
      var pending = 0f
      awaitPointerEventScope {
        while (true) {
          val event = awaitPointerEvent()
          val change = event.changes.first()
          // A mouse wheel counts in notches, a trackpad in pixels.
          pending += when (event.type) {
            PointerEventType.Scroll -> change.scrollDelta.y
            PointerEventType.PanMove -> change.panOffset.y / TrackpadStep.toPx()
            else -> continue
          }
          // Lists on the square player scroll by themselves.
          if (window?.showsSquare == true && state.top != Route.NowPlaying) {
            pending = 0f
            continue
          }
          val steps = pending.toInt()
          pending -= steps
          if (steps != 0 && state.scroll(steps, 0f)) feedback.tick()
        }
      }
    },
  ) {
    val small = needsSquare(maxWidth, maxHeight)
    val shape = window ?: remember(small) { PlayerShape(small) }
    val route = state.top
    // Home and the cover are dark in both modes.
    val darkTop = if (window == null && small) dark || route == Route.Main || route == Route.NowPlaying else theme.isDarkBody(dark)
    SystemBars(settings.fullScreen, darkTop)

    val scale = minOf(maxWidth.value / DesignWidth, maxHeight.value / DesignHeight)
    val real = LocalDensity.current
    val height = maxHeight / scale
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val top = (insets.calculateTopPadding() + topRoom) / scale
    val bottom = insets.calculateBottomPadding() / scale
    // Share the spare height: a little above the display, the rest around the wheel.
    val spare = (height - top - bottom - DisplayHeight - 10.dp - WheelSize).coerceAtLeast(0.dp)
    val displayY = top + spare * 0.14f
    val wheelY = displayY + DisplayHeight + 10.dp + spare * 0.42f

    val tallDisplay = DpRect(DpOffset((maxWidth - (DisplayWidth + 10.dp) * scale) / 2, displayY * scale), DpSize(DisplayWidth + 10.dp, DisplayHeight + 10.dp) * scale)
    // Without a window around it, the square display takes all the room.
    val squareDisplay = if (window != null) SquareWindowDisplay else DpRect(DpOffset.Zero, DpSize(maxWidth, maxHeight))
    val squareCorner = if (window != null) 25.dp else 0.dp
    val bezel = if (window != null) 5.dp else if (shape.square) 0.dp else 5.dp * scale
    val squareScale = ((minOf(squareDisplay.width, squareDisplay.height) - bezel * 2).value / SquareDesign).coerceIn(0.6f, 1.3f)
    fun scaled(by: Float) = Density(real.density * by, real.fontScale.coerceIn(1f, 1.3f))

    CompositionLocalProvider(LocalPalette provides palette, LocalDark provides dark) {
      Body(color, (wheelY + WheelSize / 2) * scale) {
        Box(Modifier.fillMaxSize().then(metal))
        Box(
          Modifier
            .placeAt { lerp(tallDisplay, squareDisplay, shape.squareness) }
            .drawBehind { drawRoundRect(palette.bezel, cornerRadius = CornerRadius(lerp(12.dp * scale, squareCorner, shape.squareness).toPx())) }
            .padding(bezel)
            .graphicsLayer {
              clip = true
              this.shape = RoundedCornerShape((lerp(12.dp * scale, squareCorner, shape.squareness) - bezel).coerceAtLeast(0.dp))
            },
        ) {
          val square = shape.showsSquare
          CompositionLocalProvider(LocalDensity provides scaled(if (square) squareScale else scale)) {
            Box(
              Modifier.fillMaxSize().graphicsLayer {
                val look = power.look
                alpha = look.screen
                translationX = look.slide * size.width
              },
            ) {
              if (square) SquareDisplay(state, feedback, if (window != null) PaddingValues() else insets / squareScale) else Display(state)
            }
            if (!power.isOn) SmallWheel(power, lit = square)
          }
        }
        if (!shape.square || shape.turning) CompositionLocalProvider(LocalDensity provides scaled(scale)) {
          val button by animateColorAsState(color, tween(350), label = "button")
          ClickWheel(
            bodyColor = button,
            feedback = feedback,
            selectedLabel = if (route == Route.NowPlaying) "" else state.rows(route).getOrNull(state.selected(route))?.label.orEmpty(),
            onScroll = state::scroll,
            onPress = state::press,
            onSelect = state::select,
            onHold = state::hold,
            modifier = Modifier.align(Alignment.TopCenter).offset(y = wheelY - (WheelTouchSize - WheelSize) / 2).graphicsLayer {
              val landing = if (state.top == Route.NowPlaying) squareDisplay.bottom - bezel - PlayKeyHeight * squareScale
              else (squareDisplay.top + squareDisplay.bottom) / 2
              translationY = (landing / scale - wheelY - WheelSize / 2).toPx() * shape.wheelShrink
              scaleX = lerp(1f, SmallWheel, shape.wheelShrink)
              scaleY = scaleX
              alpha = shape.wheelAlpha
            }.drawBehind { drawLight(power.look, (WheelSize / 2 + 3.dp).toPx()) },
          )
        }
      }
    }
  }
}

/** Fades the whole player in from black. */
private fun Modifier.turningOn(power: Power) = drawBehind { if (!power.isOn) drawRect(Color.Black) }.graphicsLayer {
  alpha = power.see
  scaleX = power.size
  scaleY = scaleX
}

/** Gives the content this place and size, and follows it without recomposing. */
private fun Modifier.placeAt(rect: () -> DpRect) = layout { content, room ->
  val at = rect()
  val placed = content.measure(Constraints.fixed(at.width.roundToPx(), at.height.roundToPx()))
  layout(room.maxWidth, room.maxHeight) { placed.place(at.left.roundToPx(), at.top.roundToPx()) }
}

private fun lerp(a: DpRect, b: DpRect, t: Float) =
  DpRect(lerp(a.left, b.left, t), lerp(a.top, b.top, t), lerp(a.right, b.right, t), lerp(a.bottom, b.bottom, t))

private operator fun PaddingValues.div(scale: Float) = PaddingValues(
  calculateLeftPadding(LayoutDirection.Ltr) / scale, calculateTopPadding() / scale,
  calculateRightPadding(LayoutDirection.Ltr) / scale, calculateBottomPadding() / scale,
)

/** Brushed metal. A new color spreads outward from the middle of the wheel. */
@Composable
private fun Body(color: Color, wheelCenter: Dp, content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
  var under by remember { mutableStateOf(color) }
  var over by remember { mutableStateOf(color) }
  val sheen = LocalPalette.current.sheen
  val reveal = remember { Animatable(1f) }
  LaunchedEffect(color) {
    if (color == over) return@LaunchedEffect
    under = over
    over = color
    reveal.snapTo(0f)
    reveal.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
  }
  Box(Modifier.fillMaxSize()) {
    Box(
      Modifier.matchParentSize().keepDrawn().drawBehind {
        drawRect(if (reveal.value < 1f) under else over)
        val center = Offset(size.width / 2, wheelCenter.toPx())
        if (reveal.value < 1f) drawCircle(over, hypot(size.width / 2, maxOf(center.y, size.height - center.y)) * reveal.value, center)
        drawRect(
          Brush.linearGradient(
            0f to sheen.first, 0.3f to Color(0x00FFFFFF), 0.6f to sheen.second, 1f to sheen.third,
            start = Offset.Zero, end = Offset(size.width, size.height * 0.2f),
          ),
        )
      },
    )
    content()
  }
}
