package com.programmersbox.clickwheel.desktop

import androidx.compose.ui.ImageComposeScene
import com.programmersbox.clickwheel.playback.DesktopOtherPlayer
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.fail

/** Controls a real player through Windows. Runs only there. */
class WindowsOtherPlayerTest {
  @Test fun showsAndControlsAnotherPlayer() {
    val program = System.getProperty("testPlayer") ?: return
    // Compose can only decode pictures once something is drawn with it.
    ImageComposeScene(1, 1).close()
    val picture = File.createTempFile("cover", ".png")
    ImageIO.write(BufferedImage(120, 120, BufferedImage.TYPE_INT_RGB), "png", picture)
    val player = ProcessBuilder(program, picture.path).inheritIO().redirectInput(ProcessBuilder.Redirect.PIPE).start()
    val other = DesktopOtherPlayer { it() }
    try {
      other.start()
      waitFor("the song") { other.now?.song?.title == "Low Orbit é" }
      val now = assertNotNull(other.now)
      assertEquals("Satellite Hearts" to "Ground \"Control\"", now.song.artist to now.song.album)
      assertEquals("test-player", now.app)
      waitFor("the cover") { other.cover(other.now!!.song.albumId)?.width == 120 }
      waitFor("the length") { other.now?.song?.durationMs == 220_000L }
      waitFor("the place") { other.positionMs in 40_000..60_000 }

      other.togglePlaying()
      waitFor("the pause") { other.now?.isPlaying == false }
      other.seekTo(100_000)
      Thread.sleep(1500)
      waitFor("the new place") { abs(other.positionMs - 100_000) < 1500 }
      other.togglePlaying()
      waitFor("playing again") { other.now?.isPlaying == true }
      other.next()
      waitFor("the next song") { other.now?.song?.title == "Glass Elevator" }
      other.previous()
      waitFor("the song before") { other.now?.song?.title == "Low Orbit é" }

      player.outputStream.close()
      waitFor("nothing after the player closed") { other.now == null }
    } finally {
      other.close()
      player.destroy()
      picture.delete()
    }
  }

  private fun waitFor(what: String, isTrue: () -> Boolean) {
    repeat(100) {
      if (isTrue()) return
      Thread.sleep(100)
    }
    fail("Did not get $what")
  }
}
