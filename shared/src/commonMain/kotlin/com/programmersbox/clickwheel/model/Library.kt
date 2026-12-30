package com.programmersbox.clickwheel.model

data class Song(
  val id: Long,
  val title: String,
  val artist: String,
  val album: String,
  val albumId: Long,
  val track: Int = 0,
  val durationMs: Long = 0,
  /** Full path of the folder that holds the file. */
  val folder: String = "",
  val addedAt: Long = 0,
  /** File path or address, on platforms where the id alone cannot find the file. */
  val location: String = "",
)

data class Album(val id: Long, val title: String, val artist: String, val songs: List<Song>)

/** Every song on the phone, grouped the ways the menus need. */
class Library(all: List<Song>) {
  val songs: List<Song> = all.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })

  private val byId = all.associateBy { it.id }

  val albums: List<Album> by lazy {
    all.groupBy { it.albumId }
      .map { (id, songs) ->
        val artists = songs.map { it.artist }.distinct()
        Album(id, songs.first().album, artists.singleOrNull() ?: "Various Artists", songs.sortedBy { it.track })
      }
      .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
  }

  /** Artist name to the albums they appear on. */
  val artists: Map<String, List<Album>> by lazy {
    songs.map { it.artist }.distinct().sortedWith(String.CASE_INSENSITIVE_ORDER).associateWith { artist ->
      albums.filter { album -> album.songs.any { it.artist == artist } }
    }
  }

  /** Full folder path to its songs, ordered by folder name. */
  val folders: Map<String, List<Song>> by lazy {
    val byFolder = songs.groupBy { it.folder }
    byFolder.keys
      .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { path: String -> folderName(path) }.thenBy { it })
      .associateWith(byFolder::getValue)
  }

  val recentlyAdded: List<Song> by lazy { all.sortedByDescending { it.addedAt }.take(50) }

  fun song(id: Long?): Song? = byId[id]

  fun album(id: Long): Album? = albums.firstOrNull { it.id == id }

  /** Looks songs up by id, leaving out any that are no longer on the phone. */
  fun existing(ids: List<Long>): List<Song> = ids.mapNotNull(byId::get)
}

fun folderName(path: String): String = path.trimEnd('/', '\\').substringAfterLast('/').substringAfterLast('\\').ifEmpty { "Storage" }
