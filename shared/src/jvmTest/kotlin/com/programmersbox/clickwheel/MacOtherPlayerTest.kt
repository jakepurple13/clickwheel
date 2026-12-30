package com.programmersbox.clickwheel

import com.programmersbox.clickwheel.playback.HelperMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MacOtherPlayerTest {
  private val line =
    """{"kind":"song","pid":7,"app":"Spotify","title":"Low Orbit","artist":"Satellite Hearts","album":"Ground Control",
      "duration":221.5,"elapsed":90,"since":1000,"rate":1,"playing":true,"coverId":42,"new":"ignored"}"""
  private val message = HelperMessage.parse(line)!!

  @Test fun readsASong() {
    val now = message.toSong()
    assertEquals("Spotify", now.app)
    assertEquals(listOf("Low Orbit", "Satellite Hearts", "Ground Control"), now.song.run { listOf(title, artist, album) })
    assertEquals(221_500, now.song.durationMs)
    assertEquals(42, now.song.albumId)
  }

  @Test fun positionMovesOnlyWhilePlaying() {
    assertEquals(95_000, message.positionMs(1_005_000))
    assertEquals(90_000, message.copy(playing = false).positionMs(1_005_000))
    assertEquals(100_000, message.copy(rate = 2.0).positionMs(1_005_000))
    assertEquals(221_500, message.positionMs(9_000_000))
  }

  @Test fun liveStreamHasNoEnd() = assertEquals(8_090_000, message.copy(duration = 0.0).positionMs(9_000_000))

  @Test fun brokenLineIsIgnored() = assertNull(HelperMessage.parse("not json"))
}
