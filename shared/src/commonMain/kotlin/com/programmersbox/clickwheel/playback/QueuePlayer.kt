package com.programmersbox.clickwheel.playback

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.programmersbox.clickwheel.model.Repeat
import com.programmersbox.clickwheel.model.Song

/** Plays one file at a time. Calls and callbacks happen on the main thread. */
interface AudioEngine {
  var onEnd: () -> Unit
  var onError: () -> Unit
  val positionMs: Long

  /** Replaces the current song. It stays paused until [play]. */
  fun load(song: Song)
  fun play()
  fun pause()
  fun seekTo(ms: Long)
  fun release()
}

/**
 * Turns a single-file [engine] into a player with a queue, shuffle and repeat.
 *
 * @param onChange receives every change of song or play state, for lock screens and similar.
 */
class QueuePlayer(
  private val engine: AudioEngine,
  private val onChange: (NowPlaying, Song?) -> Unit = { _, _ -> },
) : MusicPlayer {
  private var songs = emptyList<Song>()

  /** Positions in [songs], in the order they play. */
  private var order = emptyList<Int>()
  private var place = 0
  private var shuffle = false
  private var repeat = Repeat.Off
  private var ended = false
  private var failures = 0
  private var attempts = 0

  override var now by mutableStateOf(NowPlaying())
    private set
  override val positionMs get() = if (songs.isEmpty()) 0 else engine.positionMs

  init {
    engine.onEnd = {
      failures = 0
      when {
        repeat == Repeat.One -> start(place)
        place < order.lastIndex || repeat == Repeat.All -> start((place + 1) % order.size)
        else -> {
          ended = true
          publish(playing = false)
        }
      }
    }
    // Skip files that were deleted or cannot be read, and stop once nothing in the queue plays.
    engine.onError = {
      failures++
      if (failures < songs.size && (place < order.lastIndex || repeat == Repeat.All)) {
        start((place + 1) % order.size, keepFailures = true)
      } else {
        failures = 0
        ended = true
        publish(playing = false)
      }
    }
  }

  override fun play(songs: List<Song>, start: Int) {
    if (songs.isEmpty()) return
    this.songs = songs
    arrange(start.coerceIn(songs.indices))
    start(place)
  }

  override fun togglePlaying() {
    when {
      songs.isEmpty() -> return
      now.isPlaying -> pause()
      ended -> start(if (place == order.lastIndex) 0 else place)
      else -> resume()
    }
  }

  fun pause() {
    if (!now.isPlaying) return
    engine.pause()
    publish(playing = false)
  }

  fun resume() {
    if (songs.isEmpty() || now.isPlaying) return
    if (ended) return togglePlaying()
    engine.play()
    publish(playing = true)
  }

  override fun next() {
    if (songs.isEmpty()) return
    failures = 0
    if (place < order.lastIndex || repeat == Repeat.All) start((place + 1) % order.size, play = now.isPlaying || ended)
  }

  override fun previous() {
    if (songs.isEmpty()) return
    failures = 0
    val before = if (place > 0) place - 1 else if (repeat == Repeat.All) order.lastIndex else 0
    if (engine.positionMs > RESTART_AFTER_MS || before == place) seekTo(0) else start(before, play = now.isPlaying || ended)
  }

  override fun seekTo(ms: Long) {
    if (songs.isEmpty()) return
    if (ended) return start(place)
    engine.seekTo(ms)
    onChange(now, current)
  }

  override fun setShuffle(on: Boolean) {
    if (shuffle == on) return
    shuffle = on
    if (songs.isNotEmpty()) arrange(order[place])
  }

  override fun setRepeat(repeat: Repeat) {
    this.repeat = repeat
  }

  override fun release() = engine.release()

  private val current get() = order.getOrNull(place)?.let(songs::get)

  /** Rebuilds the order around [index]. A shuffled order starts with it, so every other song still gets a turn. */
  private fun arrange(index: Int) {
    order = if (shuffle) listOf(index) + (songs.indices - index).shuffled() else songs.indices.toList()
    place = if (shuffle) 0 else index
  }

  private fun start(place: Int, play: Boolean = true, keepFailures: Boolean = false) {
    if (!keepFailures) failures = 0
    this.place = place
    ended = false
    val attempt = ++attempts
    now = nowPlaying(play)
    engine.load(songs[order[place]])
    // A broken file may report its error at once, which moves on to another song from inside these calls.
    if (play && attempt == attempts) engine.play()
    if (attempt == attempts) onChange(now, current)
  }

  private fun publish(playing: Boolean) {
    now = nowPlaying(playing)
    onChange(now, current)
  }

  private fun nowPlaying(playing: Boolean) = NowPlaying(current?.id, playing, order.getOrElse(place) { 0 }, songs.size)

  private companion object {
    const val RESTART_AFTER_MS = 3000
  }
}
