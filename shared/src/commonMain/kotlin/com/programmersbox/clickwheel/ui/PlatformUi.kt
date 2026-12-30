package com.programmersbox.clickwheel.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates

data class Battery(val level: Float, val plugged: Boolean)

/** The current battery, or null on a device without one. */
@Composable
expect fun rememberBattery(): Battery?

/** Hides or shows the phone's own bars, with light icons on a [dark] body. */
@Composable
expect fun SystemBars(hidden: Boolean, dark: Boolean)

/** Keeps drags inside [area] from turning into the phone's back swipe. */
expect fun Modifier.keepFromBackSwipe(area: (LayoutCoordinates) -> Rect): Modifier
