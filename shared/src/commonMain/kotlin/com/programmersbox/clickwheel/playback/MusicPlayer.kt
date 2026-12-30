package com.programmersbox.clickwheel.playback

import com.programmersbox.clickwheel.model.Repeat
import com.programmersbox.clickwheel.model.Song

data class NowPlaying(
  val songId: Long? = null,
  val isPlaying: Boolean = false,
  val index: Int = 0,
  val count: Int = 0,
)

/** Plays a queue of songs. All calls must come from the main thread. */
interface MusicPlayer {
  /** Backed by Compose state, so screens update when it changes. */
  val now: NowPlaying
  val positionMs: Long

  suspend fun connect() {}
  fun play(songs: List<Song>, start: Int)
  fun togglePlaying()
  fun next()

  /** Restarts the song, or goes to the one before when it has only just begun. */
  fun previous()
  fun seekTo(ms: Long)
  fun setShuffle(on: Boolean)
  fun setRepeat(repeat: Repeat)
  fun release()
}
