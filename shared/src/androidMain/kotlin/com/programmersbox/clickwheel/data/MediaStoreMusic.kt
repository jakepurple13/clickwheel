package com.programmersbox.clickwheel.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.programmersbox.clickwheel.MusicSource
import com.programmersbox.clickwheel.model.Song
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val MUSIC_PERMISSION =
  if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

/** The music Android has indexed on this phone. */
class MediaStoreMusic(private val context: Context) : MusicSource {
  private var observer: ContentObserver? = null

  override val allowed get() = context.checkSelfPermission(MUSIC_PERMISSION) == PackageManager.PERMISSION_GRANTED
  override val emptyHint = "Copy audio files to this phone, then press the middle button to look again."

  @Suppress("DEPRECATION") // DATA is the only column that names the folder on every supported version.
  override suspend fun songs(): List<Song> = withContext(Dispatchers.IO) {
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
    context.contentResolver.query(
      MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, columns, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, null,
    )?.use { c ->
      buildList {
        while (c.moveToNext()) add(
          Song(
            id = c.getLong(0),
            title = c.getString(1) ?: "Untitled",
            artist = c.getString(2).orUnknown(UNKNOWN_ARTIST),
            album = c.getString(3).orUnknown(UNKNOWN_ALBUM),
            albumId = c.getLong(4),
            track = c.getInt(5),
            durationMs = c.getLong(6),
            folder = c.getString(7)?.let { File(it).parent }.orEmpty(),
            addedAt = c.getLong(8),
          ),
        )
      }
    }.orEmpty()
  }

  override suspend fun cover(albumId: Long): ImageBitmap? = withContext(Dispatchers.IO) {
    try {
      if (Build.VERSION.SDK_INT >= 29) {
        val uri = ContentUris.withAppendedId(MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI, albumId)
        context.contentResolver.loadThumbnail(uri, Size(COVER_SIZE, COVER_SIZE), null)
      } else {
        context.contentResolver.openInputStream(artUri(albumId))?.use {
          BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 })
        }
      }
    } catch (_: IOException) {
      null
    } catch (_: SecurityException) {
      null
    }?.asImageBitmap()
  }

  override fun watch(onChange: () -> Unit) {
    close()
    observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
      override fun onChange(selfChange: Boolean) = onChange()
    }.also { context.contentResolver.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, it) }
  }

  override fun close() {
    observer?.let(context.contentResolver::unregisterContentObserver)
    observer = null
  }

  private fun String?.orUnknown(fallback: String) =
    if (isNullOrBlank() || this == MediaStore.UNKNOWN_STRING) fallback else this

  companion object {
    fun artUri(albumId: Long): Uri =
      ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)
  }
}
