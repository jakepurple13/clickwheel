package com.programmersbox.clickwheel.nav

import com.programmersbox.clickwheel.Features
import com.programmersbox.clickwheel.model.Album
import com.programmersbox.clickwheel.model.Library
import com.programmersbox.clickwheel.model.Settings
import com.programmersbox.clickwheel.model.Song
import com.programmersbox.clickwheel.model.Style
import com.programmersbox.clickwheel.model.ThemeColor
import com.programmersbox.clickwheel.model.folderName

sealed interface Action {
  data class Go(val route: Route) : Action
  data class Play(val song: Song) : Action
  data class PickTheme(val theme: ThemeColor) : Action
  data object ShuffleAll : Action
  data object CycleAppearance : Action
  data object CycleStyle : Action
  data object ToggleFullScreen : Action
  data object ToggleShuffle : Action
  data object CycleRepeat : Action
  data object ToggleClicker : Action
  data object ToggleHaptics : Action
  data object Update : Action
  /** For a row that only tells something. */
  data object None : Action
}

data class Row(
  val label: String,
  val action: Action,
  val sub: String? = null,
  /** Shows this album's cover beside the label. */
  val albumId: Long? = null,
  /** Text at the right edge, such as "On". */
  val value: String? = null,
) {
  val song: Song? get() = (action as? Action.Play)?.song
}

fun Route.usesTallRows() = this is Route.Albums || this is Route.ArtistAlbums

/** Short menus that leave room for a cover beside them in the Classic style. */
fun Route.isSplitMenu() = this is Route.Main || this is Route.Music || this is Route.Playlists || this is Route.Folders

/** The album whose cover stands beside [selected] in a split menu, or null when there is no music. */
fun previewAlbum(route: Route, selected: Int, row: Row?, library: Library, playing: Long?, other: Song? = null): Long? {
  val target = (row?.action as? Action.Go)?.route
  if (target == Route.Other && other != null) return other.albumId
  val own = when (target) {
    Route.NowPlaying -> library.song(playing)
    is Route.FolderSongs -> library.folders[target.path]?.firstOrNull()
    Route.RecentlyAdded -> library.recentlyAdded.firstOrNull()
    else -> null
  }
  if (own != null) return own.albumId
  if (library.albums.isEmpty()) return null
  // Any cover will do for the other rows, as long as each row keeps its own.
  return library.albums[(selected * 3 + route.title.length) % library.albums.size].id
}

/**
 * The contents of every list screen. Screens that are not lists return no rows.
 *
 * @param otherApp the app that plays something besides this one, "" when none does, or null where that is unknown.
 * @param update how it stands with new versions of the app, or null where it does not replace itself.
 */
fun buildRows(
  route: Route,
  library: Library,
  settings: Settings,
  features: Features = Features(),
  otherApp: String? = null,
  update: String? = null,
  version: String? = null,
): List<Row> = when (route) {
  Route.Main -> listOfNotNull(
    go(Route.Music),
    Row("Shuffle Songs", Action.ShuffleAll),
    go(Route.Settings),
    go(Route.NowPlaying),
    // Classic has no room for the name, and shows the cover instead.
    otherApp?.let { go(Route.Other).copy(value = it.ifEmpty { "Nothing" }.takeIf { settings.style != Style.Classic }) },
  )
  Route.Music -> listOfNotNull(
    Route.CoverFlow.takeIf { settings.style == Style.Classic },
    Route.Playlists, Route.Artists, Route.Albums, Route.Songs, Route.Folders,
  ).map(::go)
  Route.Playlists -> listOf(go(Route.OnTheGo), go(Route.RecentlyAdded))
  Route.Artists -> library.artists.map { (artist, albums) ->
    val only = albums.singleOrNull()?.takeIf { it.artist == artist }
    Row(artist, Action.Go(only?.let(::albumRoute) ?: Route.ArtistAlbums(artist)))
  }
  Route.Albums, Route.CoverFlow -> library.albums.map(::albumRow)
  is Route.ArtistAlbums -> library.artists[route.artist].orEmpty().map(::albumRow)
  Route.Songs -> library.songs.map(::songRow)
  Route.OnTheGo -> library.existing(settings.onTheGo).map(::songRow)
  Route.RecentlyAdded -> library.recentlyAdded.map(::songRow)
  is Route.AlbumSongs -> library.album(route.albumId)?.songs.orEmpty().map(::songRow)
  Route.Folders -> library.folders.keys.map { Row(folderName(it), Action.Go(Route.FolderSongs(it))) }
  is Route.FolderSongs -> library.folders[route.path].orEmpty().map(::songRow)
  Route.Settings -> listOfNotNull(
    Row("Theme", Action.Go(Route.Theme), value = settings.theme.label),
    Row("Appearance", Action.CycleAppearance, value = settings.appearance.label),
    Row("Style", Action.CycleStyle, value = settings.style.label),
    Row("Full Screen", Action.ToggleFullScreen, value = onOff(settings.fullScreen)).takeIf { features.fullScreen },
    Row("Shuffle", Action.ToggleShuffle, value = onOff(settings.shuffle)),
    Row("Repeat", Action.CycleRepeat, value = settings.repeat.label),
    Row("Clicker", Action.ToggleClicker, value = onOff(settings.clicker)),
    Row("Haptics", Action.ToggleHaptics, value = onOff(settings.haptics)).takeIf { features.haptics },
    version?.let { Row("Version", Action.None, value = it) },
    update?.let { Row("Update", Action.Update, value = it) },
  )
  Route.Theme -> ThemeColor.entries.map { Row(it.label, Action.PickTheme(it)) }
  Route.NowPlaying, Route.Other, is Route.Deal -> emptyList()
}

private fun go(route: Route) = Row(route.title, Action.Go(route))
private fun songRow(song: Song) = Row(song.title, Action.Play(song))
private fun albumRoute(album: Album) = Route.AlbumSongs(album.id, album.title)
private fun albumRow(album: Album) = Row(album.title, Action.Go(albumRoute(album)), album.artist, album.id)
private fun onOff(on: Boolean) = if (on) "On" else "Off"

/** First visible row after moving the selection, scrolling only as far as needed. */
fun scrollOffset(current: Int, selected: Int, visible: Int, count: Int): Int {
  val max = (count - visible).coerceAtLeast(0)
  return when {
    selected < current -> selected
    selected >= current + visible -> selected - visible + 1
    else -> current
  }.coerceIn(0, max)
}
