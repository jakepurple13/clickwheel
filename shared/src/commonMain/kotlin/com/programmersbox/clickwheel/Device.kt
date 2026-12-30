package com.programmersbox.clickwheel

import androidx.compose.ui.graphics.ImageBitmap
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.programmersbox.clickwheel.model.Song
import com.programmersbox.clickwheel.playback.MusicPlayer
import com.programmersbox.clickwheel.playback.OtherPlayer

/** The parts of the app that each platform provides in its own way. */
class Device(
  val music: MusicSource,
  val player: MusicPlayer,
  val volume: VolumeControl,
  val settings: DataStore<Preferences>,
  /** The version of the app, such as "1.0.0". */
  val version: String,
  val features: Features = Features(),
  /** Null where apps cannot see what others play. */
  val other: OtherPlayer? = null,
  /** Null where a store or the user takes care of new versions. */
  val updates: AppUpdates? = null,
)

/** Settings that only make sense on some devices. */
data class Features(val fullScreen: Boolean = true, val haptics: Boolean = true)

interface MusicSource {
  /** False until the user lets the app read music. */
  val allowed: Boolean

  /** Tells the user how to add music when there is none. */
  val emptyHint: String

  suspend fun songs(): List<Song>

  /** Reads an album cover, or returns null when the album has none. */
  suspend fun cover(albumId: Long): ImageBitmap?

  /** Calls [onChange] on the main thread whenever songs may have been added or removed. */
  fun watch(onChange: () -> Unit)

  fun close()
}

/** Volume in whole steps from zero to [max]. */
interface VolumeControl {
  val max: Int
  var level: Int
}
