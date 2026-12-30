package com.programmersbox.clickwheel.model

enum class ThemeColor(val label: String, val argb: Long, val darkArgb: Long) {
  Blue("Blue", 0xFF4A9CCC, 0xFF1D4A66),
  Green("Green", 0xFF8FBF4D, 0xFF3D5A22),
  Pink("Pink", 0xFFE0709C, 0xFF6D2C48),
  Silver("Silver", 0xFFC3C7CB, 0xFF3F444A),
  Orange("Orange", 0xFFEE8B3A, 0xFF7D4316),
  Black("Black", 0xFF33363B, 0xFF17181A),
}

enum class Repeat(val label: String) {
  Off("Off"),
  One("One"),
  All("All");

  fun next(): Repeat = entries[(ordinal + 1) % entries.size]
}

/** System follows the device's own dark mode setting. */
enum class Appearance(val label: String) {
  System("System"),
  Light("Light"),
  Dark("Dark");

  fun next(): Appearance = entries[(ordinal + 1) % entries.size]
}

/** Classic adds covers beside the menus, Cover Flow, and a tilted cover on Now Playing. */
enum class Style(val label: String) {
  Simple("Simple"),
  Classic("Classic");

  fun next(): Style = entries[(ordinal + 1) % entries.size]
}

data class Settings(
  val theme: ThemeColor = ThemeColor.Blue,
  val appearance: Appearance = Appearance.System,
  val style: Style = Style.Simple,
  /** Hides the status and navigation bars. */
  val fullScreen: Boolean = true,
  /** Keeps the desktop window above all others. */
  val keepOnTop: Boolean = false,
  /** Makes the desktop player square. Other devices choose by the room they have. */
  val square: Boolean = false,
  val shuffle: Boolean = false,
  val repeat: Repeat = Repeat.Off,
  val clicker: Boolean = true,
  val haptics: Boolean = true,
  val onTheGo: List<Long> = emptyList(),
)
