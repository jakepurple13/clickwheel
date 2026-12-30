package com.programmersbox.clickwheel

import com.programmersbox.clickwheel.data.ScanIndex
import com.programmersbox.clickwheel.data.TrackTags
import com.programmersbox.clickwheel.data.songFrom
import com.programmersbox.clickwheel.data.stableId
import com.programmersbox.clickwheel.data.trackNumber
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class TagsTest {
  @Test fun untaggedFileUsesItsName() {
    val song = songFrom("Mix/My Song.mp3", TrackTags(title = " "), 0, "")
    assertEquals("My Song", song.title)
    assertEquals("Unknown Artist", song.artist)
    assertEquals("Mix", song.folder)
  }

  @Test fun guestArtistsStayOnOneAlbum() {
    val a = songFrom("A/1.mp3", TrackTags(artist = "Ann", albumArtist = "Various", album = "Hits"), 0, "")
    val b = songFrom("B/2.mp3", TrackTags(artist = "Bob", albumArtist = "Various", album = "Hits"), 0, "")
    assertEquals(a.albumId, b.albumId)
  }

  @Test fun sameTitleByDifferentArtistsStaysSeparate() {
    val a = songFrom("A/1.mp3", TrackTags(albumArtist = "Ann", album = "Greatest Hits"), 0, "")
    val b = songFrom("B/1.mp3", TrackTags(albumArtist = "Bob", album = "Greatest Hits"), 0, "")
    assertNotEquals(a.albumId, b.albumId)
  }

  @Test fun idsMatchThePublishedHash() = assertEquals(0xaf63dc4c8601ec8cUL.toLong(), stableId("a"))

  @Test fun trackNumbers() {
    assertEquals(3, trackNumber("3/12"))
    assertEquals(0, trackNumber("A1"))
    assertEquals(0, trackNumber(null))
  }

  @Test fun indexForgetsDeletedFilesAndSurvivesDamage() {
    var saved: String? = "not json"
    fun open() = ScanIndex({ saved }, { saved = it })
    open().run {
      assertEquals(false, knows("a.mp3", 1, 1))
      add("a.mp3", 1, 1, TrackTags("A"))
      add("b.mp3", 1, 1, TrackTags("B"))
      finish()
    }
    open().run {
      assertEquals(true, knows("a.mp3", 1, 1))
      assertEquals(false, knows("a.mp3", 1, 2))
      keep("a.mp3")
      assertEquals("A", tags("a.mp3")?.title)
      finish()
    }
    assertEquals(false, open().knows("b.mp3", 1, 1))
  }

  @Test fun anInterruptedScanKeepsWhatItRead() {
    val index = ScanIndex({ null }, {})
    index.add("a.mp3", 10, 20, null)
    assertTrue(index.knows("a.mp3", 10, 20))
    index.keep("a.mp3")
    index.finish()
    assertEquals(setOf("a.mp3"), index.paths)
  }
}
