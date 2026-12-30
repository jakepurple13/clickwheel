package com.programmersbox.clickwheel.nav

import androidx.navigation3.runtime.NavKey
import com.programmersbox.clickwheel.model.folderName
import kotlinx.serialization.Serializable

/** What the screen with the songs of other apps is called on this device. */
internal expect val otherAppsTitle: String

@Serializable
sealed interface Route : NavKey {
  val title: String

  @Serializable data object Main : Route { override val title get() = "Clickwheel" }
  @Serializable data object Music : Route { override val title get() = "Music" }
  @Serializable data object Playlists : Route { override val title get() = "Playlists" }
  @Serializable data object Artists : Route { override val title get() = "Artists" }
  @Serializable data object Albums : Route { override val title get() = "Albums" }
  @Serializable data object CoverFlow : Route { override val title get() = "Cover Flow" }
  @Serializable data object Songs : Route { override val title get() = "Songs" }
  @Serializable data object Folders : Route { override val title get() = "Folders" }
  @Serializable data object OnTheGo : Route { override val title get() = "On-The-Go" }
  @Serializable data object RecentlyAdded : Route { override val title get() = "Recently Added" }
  @Serializable data class ArtistAlbums(val artist: String) : Route { override val title get() = artist }
  @Serializable data class AlbumSongs(val albumId: Long, override val title: String) : Route
  @Serializable data class FolderSongs(val path: String) : Route { override val title get() = folderName(path) }
  @Serializable data object Settings : Route { override val title get() = "Settings" }
  @Serializable data object Theme : Route { override val title get() = "Theme" }
  @Serializable data object NowPlaying : Route { override val title get() = "Now Playing" }

  /** What another app plays. */
  @Serializable data object Other : Route { override val title get() = otherAppsTitle }

  /** The card-dealing animation that ends on [songId]. */
  @Serializable data class Deal(val songId: Long) : Route { override val title get() = "Shuffle Songs" }
}
