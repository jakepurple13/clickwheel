package com.programmersbox.clickwheel.data

import com.programmersbox.clickwheel.model.Song
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

const val UNKNOWN_ARTIST = "Unknown Artist"
const val UNKNOWN_ALBUM = "Unknown Album"

/** File types that both FFmpeg and Apple's player can read, apart from Ogg, which Apple's cannot. */
val AUDIO_TYPES = setOf("mp3", "m4a", "aac", "flac", "wav", "aif", "aiff", "caf")

/** What a music file says about itself. Blank or missing values are filled in by [songFrom]. */
@Serializable
data class TrackTags(
  val title: String? = null,
  val artist: String? = null,
  val albumArtist: String? = null,
  val album: String? = null,
  val track: Int = 0,
  val durationMs: Long = 0,
)

/**
 * Builds a song from a file found while scanning folders.
 *
 * @param path relative to the music folder, so ids stay the same when the folder itself moves.
 */
fun songFrom(path: String, tags: TrackTags, addedAt: Long, location: String): Song {
  val folder = path.substringBeforeLast('/', "")
  val artist = tags.artist.orNull() ?: tags.albumArtist.orNull() ?: UNKNOWN_ARTIST
  val album = tags.album.orNull()
  return Song(
    id = stableId(path),
    title = tags.title.orNull() ?: path.substringAfterLast('/').substringBeforeLast('.'),
    artist = artist,
    album = album ?: UNKNOWN_ALBUM,
    // Two albums may share a title, so tell them apart by artist, or by folder when that is not tagged.
    albumId = stableId((tags.albumArtist.orNull() ?: folder) + "\u0000" + (album ?: folder)),
    track = tags.track,
    durationMs = tags.durationMs,
    folder = folder,
    addedAt = addedAt,
    location = location,
  )
}

/** Reads "3", "3/12" and similar. */
fun trackNumber(text: String?): Int = text?.substringBefore('/')?.trim()?.toIntOrNull() ?: 0

private fun String?.orNull() = this?.trim()?.takeIf { it.isNotEmpty() }

/** A 64-bit FNV-1a hash: the same text gives the same id on every platform and every launch. */
fun stableId(text: String): Long =
  text.encodeToByteArray().fold(-0x340d631b7bdddcdbL) { hash, byte -> (hash xor (byte.toLong() and 0xff)) * 0x100000001b3L }

/** Remembers the tags of files that have not changed, because opening every file is slow. */
class ScanIndex(private val readText: () -> String?, private val writeText: (String) -> Unit) {
  @Serializable
  private data class Entry(val size: Long, val modified: Long, val tags: TrackTags?)

  private var known: Map<String, Entry> = try {
    readText()?.let { Json.decodeFromString<Map<String, Entry>>(it) }.orEmpty()
  } catch (_: SerializationException) {
    emptyMap()
  }
  private var next = mutableMapOf<String, Entry>()

  /** Every file seen in the last finished scan. */
  val paths: Set<String> get() = known.keys

  /** True when [path] is unchanged, so [tags] can answer without opening the file. Also after an interrupted scan. */
  fun knows(path: String, size: Long, modified: Long) =
    (next[path] ?: known[path])?.let { it.size == size && it.modified == modified } == true

  /** The remembered tags, or null for a file that could not be read. */
  fun tags(path: String): TrackTags? = (next[path] ?: known[path])?.tags

  fun keep(path: String) {
    if (path !in next) known[path]?.let { next[path] = it }
  }

  fun add(path: String, size: Long, modified: Long, tags: TrackTags?) {
    next[path] = Entry(size, modified, tags)
  }

  /** Saves this scan and forgets files that were not seen in it. */
  fun finish() {
    val scanned = next
    next = mutableMapOf()
    if (scanned == known) return
    known = scanned
    writeText(Json.encodeToString<Map<String, Entry>>(scanned))
  }
}
