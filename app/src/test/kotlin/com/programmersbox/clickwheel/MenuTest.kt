package com.programmersbox.clickwheel

import com.programmersbox.clickwheel.model.Appearance
import com.programmersbox.clickwheel.model.Library
import com.programmersbox.clickwheel.model.Settings
import com.programmersbox.clickwheel.model.Song
import com.programmersbox.clickwheel.model.ThemeColor
import com.programmersbox.clickwheel.nav.Action
import com.programmersbox.clickwheel.nav.Route
import com.programmersbox.clickwheel.nav.buildRows
import com.programmersbox.clickwheel.nav.scrollOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class MenuTest {
  private val library = Library(listOf(Song(1, "Hi", "Ann", "One", 10), Song(2, "Yo", "Bob", "Two", 20), Song(3, "Ok", "Bob", "Three", 30)))
  private fun rows(route: Route, settings: Settings = Settings()) = buildRows(route, library, settings)

  @Test fun themeListsEveryColor() =
    assertEquals(ThemeColor.entries.map { Action.PickTheme(it) }, rows(Route.Theme).map { it.action })

  @Test fun settingsShowCurrentValues() = assertEquals(
    listOf("Pink", "Dark", "On", "Off", "Off", "On", "Off"),
    rows(Route.Settings, Settings(theme = ThemeColor.Pink, appearance = Appearance.Dark, haptics = false)).map { it.value },
  )

  @Test fun artistWithOneAlbumOpensItDirectly() = assertEquals(
    listOf(Action.Go(Route.AlbumSongs(10, "One")), Action.Go(Route.ArtistAlbums("Bob"))),
    rows(Route.Artists).map { it.action },
  )

  @Test fun onTheGoSkipsDeletedSongs() =
    assertEquals(listOf("Yo"), rows(Route.OnTheGo, Settings(onTheGo = listOf(99, 2))).map { it.label })

  @Test fun listScrollsOnlyAsFarAsNeeded() {
    assertEquals(0, scrollOffset(0, 7, 8, 20))
    assertEquals(1, scrollOffset(0, 8, 8, 20))
    assertEquals(3, scrollOffset(5, 3, 8, 20))
    assertEquals(0, scrollOffset(5, 2, 8, 4))
  }
}
