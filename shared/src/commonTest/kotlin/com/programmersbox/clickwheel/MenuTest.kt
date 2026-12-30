package com.programmersbox.clickwheel

import com.programmersbox.clickwheel.model.Appearance
import com.programmersbox.clickwheel.model.Library
import com.programmersbox.clickwheel.model.Settings
import com.programmersbox.clickwheel.model.Song
import com.programmersbox.clickwheel.model.Style
import com.programmersbox.clickwheel.model.ThemeColor
import com.programmersbox.clickwheel.nav.Action
import com.programmersbox.clickwheel.nav.Route
import com.programmersbox.clickwheel.nav.buildRows
import com.programmersbox.clickwheel.nav.previewAlbum
import com.programmersbox.clickwheel.nav.scrollOffset
import kotlin.test.assertEquals
import kotlin.test.Test

class MenuTest {
  private val library = Library(listOf(Song(1, "Hi", "Ann", "One", 10), Song(2, "Yo", "Bob", "Two", 20), Song(3, "Ok", "Bob", "Three", 30)))
  private fun rows(route: Route, settings: Settings = Settings()) = buildRows(route, library, settings)

  @Test fun themeListsEveryColor() =
    assertEquals(ThemeColor.entries.map { Action.PickTheme(it) }, rows(Route.Theme).map { it.action })

  @Test fun settingsShowCurrentValues() = assertEquals(
    listOf("Pink", "Dark", "Simple", "On", "Off", "Off", "On", "Off"),
    rows(Route.Settings, Settings(theme = ThemeColor.Pink, appearance = Appearance.Dark, haptics = false)).map { it.value },
  )

  @Test fun otherAppsHaveARowOnlyWhereTheyCanBeSeen() {
    fun last(app: String?, style: Style = Style.Simple) = buildRows(Route.Main, library, Settings(style = style), otherApp = app).last().let { it.label to it.value }
    assertEquals("Now Playing" to null, last(null))
    assertEquals(Route.Other.title to "Nothing", last(""))
    assertEquals(Route.Other.title to "Spotify", last("Spotify"))
    assertEquals(Route.Other.title to null, last("Spotify", Style.Classic))
  }

  @Test fun updatesHaveARowOnlyWhereTheAppReplacesItself() {
    fun last(update: String?) = buildRows(Route.Settings, library, Settings(), update = update).last().run { action to value }
    assertEquals(Action.ToggleHaptics to "On", last(null))
    assertEquals(Action.Update to "Restart", last("Restart"))
  }

  @Test fun settingsTellTheVersion() =
    assertEquals("1.0.0", buildRows(Route.Settings, library, Settings(), version = "1.0.0").single { it.label == "Version" }.value)

  @Test fun coverFlowAppearsOnlyInClassic() {
    assertEquals("Playlists", rows(Route.Music).first().label)
    assertEquals("Cover Flow", rows(Route.Music, Settings(style = Style.Classic)).first().label)
  }

  @Test fun menuCoversMatchTheirRow() {
    fun preview(route: Route, i: Int, playing: Long? = null) = previewAlbum(route, i, rows(route)[i], library, playing)
    assertEquals(20L, preview(Route.Main, 3, playing = 2))
    assertEquals(true, preview(Route.Main, 3) in listOf(10L, 20L, 30L))
    assertEquals(null, previewAlbum(Route.Main, 0, rows(Route.Main)[0], Library(emptyList()), null))
  }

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
