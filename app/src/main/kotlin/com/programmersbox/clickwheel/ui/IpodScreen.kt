package com.programmersbox.clickwheel.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.programmersbox.clickwheel.IpodState
import com.programmersbox.clickwheel.model.Appearance
import com.programmersbox.clickwheel.nav.Route
import com.programmersbox.clickwheel.wheel.ClickWheel
import com.programmersbox.clickwheel.wheel.WheelSize
import com.programmersbox.clickwheel.wheel.WheelTouchSize
import com.programmersbox.clickwheel.wheel.rememberFeedback
import kotlin.math.hypot

/** The design is drawn for a 330 wide face and scaled as a whole to fit the phone. */
private const val DesignWidth = 330f
private const val DesignHeight = 640f

@Composable
fun IpodScreen(state: IpodState) {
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
  SystemBars(settings.fullScreen, theme.isDarkBody(dark))

  BoxWithConstraints(Modifier.fillMaxSize()) {
    val scale = minOf(maxWidth.value / DesignWidth, maxHeight.value / DesignHeight)
    val real = LocalDensity.current
    val height = maxHeight / scale
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val top = insets.calculateTopPadding() / scale
    val bottom = insets.calculateBottomPadding() / scale
    // Share the spare height: a little above the display, the rest around the wheel.
    val spare = (height - top - bottom - DisplayHeight - 10.dp - WheelSize).coerceAtLeast(0.dp)
    val displayY = top + spare * 0.14f
    val wheelY = displayY + DisplayHeight + 10.dp + spare * 0.42f

    CompositionLocalProvider(
      LocalDensity provides Density(real.density * scale, real.fontScale.coerceIn(1f, 1.3f)),
      LocalPalette provides palette,
      LocalDark provides dark,
    ) {
      Body(color, wheelY + WheelSize / 2) {
        Display(state, Modifier.align(Alignment.TopCenter).offset(y = displayY))
        val button by animateColorAsState(color, tween(350), label = "button")
        val route = state.top
        ClickWheel(
          bodyColor = button,
          feedback = feedback,
          selectedLabel = if (route == Route.NowPlaying) "" else state.rows(route).getOrNull(state.selected(route))?.label.orEmpty(),
          onScroll = state::scroll,
          onPress = state::press,
          onSelect = state::select,
          onHold = state::hold,
          modifier = Modifier.align(Alignment.TopCenter).offset(y = wheelY - (WheelTouchSize - WheelSize) / 2),
        )
      }
    }
  }
}

/** Hides or shows the phone's own bars. While hidden, a swipe from the edge shows them for a moment. */
@Composable
private fun SystemBars(hidden: Boolean, dark: Boolean) {
  val window = LocalActivity.current?.window ?: return
  // Dialogs and other apps can bring the bars back, so apply again each time focus returns.
  val focused = LocalWindowInfo.current.isWindowFocused
  LaunchedEffect(window, hidden, dark, focused) {
    WindowCompat.getInsetsController(window, window.decorView).apply {
      systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      isAppearanceLightStatusBars = !dark
      isAppearanceLightNavigationBars = !dark
      if (hidden) hide(WindowInsetsCompat.Type.systemBars()) else show(WindowInsetsCompat.Type.systemBars())
    }
  }
}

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
  Box(
    Modifier.fillMaxSize().drawBehind {
      drawRect(under)
      val center = Offset(size.width / 2, wheelCenter.toPx())
      drawCircle(over, hypot(size.width / 2, maxOf(center.y, size.height - center.y)) * reveal.value, center)
      drawRect(
        Brush.linearGradient(
          0f to sheen.first, 0.3f to Color(0x00FFFFFF), 0.6f to sheen.second, 1f to sheen.third,
          start = Offset.Zero, end = Offset(size.width, size.height * 0.2f),
        ),
      )
    },
    content = content,
  )
}
