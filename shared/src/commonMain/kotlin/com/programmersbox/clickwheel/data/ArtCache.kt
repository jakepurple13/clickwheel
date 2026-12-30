package com.programmersbox.clickwheel.data

import androidx.compose.ui.graphics.ImageBitmap

/** Pixels along each side of a cover, enough for the largest one on screen. */
const val COVER_SIZE = 512

/** Album covers, kept in memory so a cover is ready the moment it starts flying between screens. */
class ArtCache(private val read: suspend (Long) -> ImageBitmap?) {
  /** Oldest use first. */
  private val covers = LinkedHashMap<Long, ImageBitmap>()
  private val missing = mutableSetOf<Long>()

  fun cached(albumId: Long): ImageBitmap? = covers.remove(albumId)?.also { covers[albumId] = it }

  /** Forgets which albums had no cover, so newly added artwork is found. */
  fun retryMissing() = missing.clear()

  suspend fun load(albumId: Long): ImageBitmap? {
    cached(albumId)?.let { return it }
    if (albumId in missing) return null
    val image = read(albumId)
    if (image == null) {
      missing += albumId
    } else {
      covers[albumId] = image
      if (covers.size > LIMIT) covers.remove(covers.keys.first())
    }
    return image
  }

  private companion object {
    const val LIMIT = 32
  }
}
