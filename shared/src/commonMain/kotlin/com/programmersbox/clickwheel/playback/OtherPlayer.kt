package com.programmersbox.clickwheel.playback

import androidx.compose.ui.graphics.ImageBitmap
import com.programmersbox.clickwheel.VolumeControl
import com.programmersbox.clickwheel.model.Song

/** The song that another app plays. The ids of [song] mean nothing to the library. */
data class OtherSong(val app: String, val song: Song, val isPlaying: Boolean)

/** Shows and controls whichever other app on this computer plays something. All calls must come from the main thread. */
interface OtherPlayer {
  /** Null when no other app has a song. Backed by Compose state. */
  val now: OtherSong?
  val positionMs: Long

  /** The volume of the whole computer. */
  val volume: VolumeControl

  fun cover(albumId: Long): ImageBitmap?
  fun togglePlaying()
  fun next()
  fun previous()
  fun seekTo(ms: Long)
}

/** What a Now Playing screen shows, from the own queue or from another app. */
data class Playing(
  val song: Song?,
  val isPlaying: Boolean,
  /** Where the song comes from: its place in the queue, or the name of the app. */
  val note: String?,
)
