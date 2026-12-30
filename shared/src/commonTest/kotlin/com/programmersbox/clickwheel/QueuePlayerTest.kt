package com.programmersbox.clickwheel

import com.programmersbox.clickwheel.model.Repeat
import com.programmersbox.clickwheel.model.Song
import com.programmersbox.clickwheel.playback.AudioEngine
import com.programmersbox.clickwheel.playback.QueuePlayer
import kotlin.test.Test
import kotlin.test.assertEquals

class QueuePlayerTest {
  private class FakeEngine(val broken: Set<Long> = emptySet()) : AudioEngine {
    override var onEnd = {}
    override var onError = {}
    override var positionMs = 0L
    val loaded = mutableListOf<Long>()
    var playing = false
    override fun load(song: Song) { loaded += song.id; positionMs = 0; playing = false }
    override fun play() { if (loaded.last() in broken) onError() else playing = true }
    override fun pause() { playing = false }
    override fun seekTo(ms: Long) { positionMs = ms }
    override fun release() {}
  }

  private val songs = (1L..5L).map { Song(it, "Song $it", "Artist", "Album", 1) }

  @Test fun playsInOrderAndStopsAtTheEnd() {
    val engine = FakeEngine()
    val player = QueuePlayer(engine)
    player.play(songs, 3)
    engine.onEnd()
    assertEquals(5L, player.now.songId)
    engine.onEnd()
    assertEquals(false, player.now.isPlaying)
    assertEquals(listOf(4L, 5L), engine.loaded)
  }

  @Test fun playingAgainAfterTheEndStartsOver() {
    val engine = FakeEngine()
    val player = QueuePlayer(engine)
    player.play(songs, 4)
    engine.onEnd()
    player.togglePlaying()
    assertEquals(1L, player.now.songId)
    assertEquals(true, engine.playing)
  }

  @Test fun shufflePlaysEverySongOnceStartingWithTheChosenOne() {
    val engine = FakeEngine()
    val player = QueuePlayer(engine)
    player.setShuffle(true)
    player.play(songs, 2)
    repeat(4) { engine.onEnd() }
    assertEquals(3L, engine.loaded.first())
    assertEquals(songs.map { it.id }, engine.loaded.sorted())
  }

  @Test fun turningShuffleOffContinuesFromTheSameSong() {
    val engine = FakeEngine()
    val player = QueuePlayer(engine)
    player.setShuffle(true)
    player.play(songs, 1)
    player.setShuffle(false)
    player.next()
    assertEquals(3L, player.now.songId)
  }

  @Test fun repeatModes() {
    val engine = FakeEngine()
    val player = QueuePlayer(engine)
    player.play(songs, 4)
    player.setRepeat(Repeat.One)
    engine.onEnd()
    assertEquals(5L, player.now.songId)
    player.setRepeat(Repeat.All)
    engine.onEnd()
    assertEquals(1L, player.now.songId)
    player.previous()
    assertEquals(5L, player.now.songId)
  }

  @Test fun previousRestartsASongThatHasBeenPlayingAWhile() {
    val engine = FakeEngine()
    val player = QueuePlayer(engine)
    player.play(songs, 2)
    engine.positionMs = 10_000
    player.previous()
    assertEquals(3L, player.now.songId)
    assertEquals(0L, engine.positionMs)
    player.previous()
    assertEquals(2L, player.now.songId)
  }

  @Test fun skippingWhilePausedStaysPaused() {
    val engine = FakeEngine()
    val player = QueuePlayer(engine)
    player.play(songs, 0)
    player.togglePlaying()
    player.next()
    assertEquals(2L, player.now.songId)
    assertEquals(false, player.now.isPlaying)
    assertEquals(false, engine.playing)
  }

  @Test fun brokenFilesAreSkipped() {
    val engine = FakeEngine(broken = setOf(2, 3))
    val player = QueuePlayer(engine)
    player.play(songs, 0)
    engine.onEnd()
    assertEquals(4L, player.now.songId)
    assertEquals(true, player.now.isPlaying)
  }

  @Test fun givesUpWhenNothingPlays() {
    val engine = FakeEngine(broken = songs.map { it.id }.toSet())
    val player = QueuePlayer(engine)
    player.setRepeat(Repeat.All)
    player.play(songs, 0)
    assertEquals(false, player.now.isPlaying)
    assertEquals(5, engine.loaded.size)
  }
}
