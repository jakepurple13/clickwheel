package com.programmersbox.clickwheel

import com.programmersbox.clickwheel.model.Library
import com.programmersbox.clickwheel.model.Song
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryTest {
  private val library = Library(
    listOf(
      Song(1, "b side", "Ann", "One", 10, track = 2, folder = "/sd/Music", addedAt = 1),
      Song(2, "A side", "Ann", "One", 10, track = 1, folder = "/sd/Music", addedAt = 3),
      Song(3, "Zed", "Ann", "Mix", 20, folder = "/sd/Download", addedAt = 2),
      Song(4, "Yak", "Bob", "Mix", 20, folder = "/card/Music", addedAt = 4),
    ),
  )

  @Test fun songsIgnoreCaseWhenSorting() =
    assertEquals(listOf("A side", "b side", "Yak", "Zed"), library.songs.map { it.title })

  @Test fun albumTracksKeepTrackOrder() =
    assertEquals(listOf(2L, 1L), library.album(10)!!.songs.map { it.id })

  @Test fun mixedAlbumIsVariousArtists() = assertEquals("Various Artists", library.album(20)!!.artist)

  @Test fun artistListsEveryAlbumTheyAppearOn() =
    assertEquals(listOf("Mix", "One"), library.artists["Ann"]!!.map { it.title })

  @Test fun foldersWithTheSameNameStaySeparate() =
    assertEquals(listOf("/sd/Download", "/card/Music", "/sd/Music"), library.folders.keys.toList())

  @Test fun missingSongsAreLeftOut() =
    assertEquals(listOf(4L, 1L), library.existing(listOf(4, 99, 1)).map { it.id })

  @Test fun recentlyAddedIsNewestFirst() = assertEquals(4L, library.recentlyAdded.first().id)
}
