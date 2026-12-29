package com.programmersbox.clickwheel.data

import android.content.ContentUris
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Album covers, kept in memory so a cover is ready the moment it starts flying between screens. */
class ArtCache(private val context: Context) {
  private val covers = object : LruCache<Long, ImageBitmap>(32 * 1024) {
    override fun sizeOf(key: Long, value: ImageBitmap) = value.width * value.height * 4 / 1024
  }
  private val missing = mutableSetOf<Long>()

  fun cached(albumId: Long): ImageBitmap? = covers[albumId]

  /** Forgets which albums had no cover, so newly added artwork is found. */
  fun retryMissing() = missing.clear()

  suspend fun load(albumId: Long): ImageBitmap? {
    cached(albumId)?.let { return it }
    if (albumId in missing) return null
    val bitmap = withContext(Dispatchers.IO) { read(albumId) }?.asImageBitmap()
    if (bitmap == null) missing += albumId else covers.put(albumId, bitmap)
    return bitmap
  }

  private fun read(albumId: Long) = try {
    if (Build.VERSION.SDK_INT >= 29) {
      val uri = ContentUris.withAppendedId(MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI, albumId)
      context.contentResolver.loadThumbnail(uri, Size(SIZE, SIZE), null)
    } else {
      context.contentResolver.openInputStream(artUri(albumId))?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 })
      }
    }
  } catch (_: IOException) {
    null
  } catch (_: SecurityException) {
    null
  }

  companion object {
    private const val SIZE = 512

    fun artUri(albumId: Long): Uri =
      ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)
  }
}
