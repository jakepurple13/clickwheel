package com.programmersbox.clickwheel.data

import android.content.Context
import android.provider.MediaStore
import com.programmersbox.clickwheel.model.Library
import com.programmersbox.clickwheel.model.Song
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Suppress("DEPRECATION") // DATA is the only column that names the folder on every supported version.
suspend fun loadLibrary(context: Context): Library = withContext(Dispatchers.IO) {
  val columns = arrayOf(
    MediaStore.Audio.Media._ID,
    MediaStore.Audio.Media.TITLE,
    MediaStore.Audio.Media.ARTIST,
    MediaStore.Audio.Media.ALBUM,
    MediaStore.Audio.Media.ALBUM_ID,
    MediaStore.Audio.Media.TRACK,
    MediaStore.Audio.Media.DURATION,
    MediaStore.Audio.Media.DATA,
    MediaStore.Audio.Media.DATE_ADDED,
  )
  val songs = context.contentResolver.query(
    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, columns, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, null,
  )?.use { c ->
    buildList {
      while (c.moveToNext()) add(
        Song(
          id = c.getLong(0),
          title = c.getString(1) ?: "Untitled",
          artist = c.getString(2).orUnknown("Unknown Artist"),
          album = c.getString(3).orUnknown("Unknown Album"),
          albumId = c.getLong(4),
          track = c.getInt(5),
          durationMs = c.getLong(6),
          folder = c.getString(7)?.let { File(it).parent }.orEmpty(),
          addedAt = c.getLong(8),
        ),
      )
    }
  }.orEmpty()
  // Group everything here so the first visit to a menu does no work on the main thread.
  Library(songs).also { it.albums; it.artists; it.folders; it.recentlyAdded }
}

private fun String?.orUnknown(fallback: String) =
  if (isNullOrBlank() || this == MediaStore.UNKNOWN_STRING) fallback else this
