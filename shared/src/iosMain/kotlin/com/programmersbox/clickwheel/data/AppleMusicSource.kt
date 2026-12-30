package com.programmersbox.clickwheel.data

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.programmersbox.clickwheel.MusicSource
import com.programmersbox.clickwheel.model.Song
import com.programmersbox.clickwheel.playback.observe
import kotlin.concurrent.Volatile
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import platform.AVFoundation.AVMetadataCommonKeyAlbumName
import platform.AVFoundation.AVMetadataCommonKeyArtist
import platform.AVFoundation.AVMetadataCommonKeyArtwork
import platform.AVFoundation.AVMetadataCommonKeyTitle
import platform.AVFoundation.AVMetadataItem
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.availableMetadataFormats
import platform.AVFoundation.commonKey
import platform.AVFoundation.commonMetadata
import platform.AVFoundation.dataValue
import platform.AVFoundation.duration
import platform.AVFoundation.identifier
import platform.AVFoundation.metadataForFormat
import platform.AVFoundation.numberValue
import platform.AVFoundation.playable
import platform.AVFoundation.stringValue
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.CoreMedia.CMTimeGetSeconds
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileModificationDate
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile
import platform.MediaPlayer.MPMediaItem
import platform.MediaPlayer.MPMediaLibrary
import platform.MediaPlayer.MPMediaLibraryAuthorizationStatusAuthorized
import platform.MediaPlayer.MPMediaLibraryDidChangeNotification
import platform.MediaPlayer.MPMediaQuery
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import platform.UIKit.UIImage
import platform.UIKit.UIImagePNGRepresentation
import platform.darwin.NSObjectProtocol
import platform.Foundation.NSNotificationCenter
import platform.posix.memcpy

internal fun directory(kind: ULong): String {
  val path = NSSearchPathForDirectoriesInDomains(kind, NSUserDomainMask, true).first() as String
  return path
}

/** Songs in the app's folder in the Files app, together with the playable ones in the Music library. */
@OptIn(ExperimentalForeignApi::class)
class AppleMusicSource : MusicSource {
  private val files = NSFileManager.defaultManager
  private val root = directory(NSDocumentDirectory)
  private val indexPath = directory(NSApplicationSupportDirectory) + "/songs.json"
  private val index = ScanIndex(
    { NSString.stringWithContentsOfFile(indexPath, NSUTF8StringEncoding, null) },
    { @Suppress("CAST_NEVER_SUCCEEDS") (it as NSString).writeToFile(indexPath, true, NSUTF8StringEncoding, null) },
  )
  private val scanning = Mutex()
  private var observers = emptyList<NSObjectProtocol>()
  @Volatile private var albumFiles = emptyMap<Long, List<String>>()
  @Volatile private var albumItems = emptyMap<Long, MPMediaItem>()

  /** The Files folder needs no permission, so there is always something to show. */
  override val allowed = true
  override val emptyHint =
    "In the Files app, copy songs into On My iPhone, Clickwheel. Songs synced to the Music app appear too, if you allow it."

  init {
    files.createDirectoryAtPath(directory(NSApplicationSupportDirectory), true, null, null)
  }

  override suspend fun songs(): List<Song> = withContext(Dispatchers.IO) {
    scanning.withLock { fileSongs() + librarySongs() }
  }

  private fun fileSongs(): List<Song> {
    val found = files.enumeratorAtPath(root)
    val paths = generateSequence { found?.nextObject() as String? }
      .filter { it.substringAfterLast('.').lowercase() in AUDIO_TYPES && !it.substringAfterLast('/').startsWith('.') }
      .toList()
    val songs = paths.mapNotNull { path ->
      val full = "$root/$path"
      val facts = files.attributesOfItemAtPath(full, null) ?: return@mapNotNull null
      val size = (facts[NSFileSize] as? NSNumber)?.longLongValue ?: 0
      val modified = (facts[NSFileModificationDate] as? NSDate)?.timeIntervalSince1970?.toLong() ?: 0
      if (index.knows(path, size, modified)) index.keep(path) else index.add(path, size, modified, readTags(full))
      index.tags(path)?.let { songFrom(path, it, modified, full) }
    }
    index.finish()
    albumFiles = songs.groupBy({ it.albumId }, { it.location }).mapValues { it.value.take(5) }
    return songs
  }

  /** Returns null when the file holds no readable audio. */
  private fun readTags(path: String): TrackTags? {
    val asset = AVURLAsset(uRL = NSURL.fileURLWithPath(path), options = null)
    if (!asset.playable) return null
    val common = asset.commonMetadata.filterIsInstance<AVMetadataItem>()
    val all = asset.availableMetadataFormats.filterIsInstance<String>()
      .flatMap { asset.metadataForFormat(it).filterIsInstance<AVMetadataItem>() }
    fun common(key: String?) = common.firstOrNull { it.commonKey == key }?.stringValue
    fun tag(vararg names: String) = all.firstOrNull { it.identifier?.lowercase() in names }
    return TrackTags(
      title = common(AVMetadataCommonKeyTitle) ?: tag("vorb/title")?.stringValue,
      artist = common(AVMetadataCommonKeyArtist) ?: tag("vorb/artist")?.stringValue,
      albumArtist = tag("id3/tpe2", "itsk/aart", "vorb/albumartist", "vorb/album_artist")?.stringValue,
      album = common(AVMetadataCommonKeyAlbumName) ?: tag("vorb/album")?.stringValue,
      track = tag("id3/trck", "itsk/trkn", "vorb/tracknumber", "vorb/track")?.let(::track) ?: 0,
      durationMs = CMTimeGetSeconds(asset.duration).let { if (it.isNaN()) 0 else (it * 1000).toLong() },
    )
  }

  /** ID3 writes "3/12". iTunes writes bytes, with the number in the fourth. */
  private fun track(item: AVMetadataItem): Int {
    item.stringValue?.let { text -> trackNumber(text).takeIf { it > 0 }?.let { return it } }
    val bytes = item.dataValue?.toByteArray() ?: return item.numberValue?.intValue ?: 0
    return if (bytes.size >= 4) (bytes[2].toInt() and 0xff) * 256 + (bytes[3].toInt() and 0xff) else 0
  }

  private fun librarySongs(): List<Song> {
    if (MPMediaLibrary.authorizationStatus() != MPMediaLibraryAuthorizationStatusAuthorized) return emptyList()
    val items = MPMediaQuery.songsQuery().items.orEmpty().filterIsInstance<MPMediaItem>()
      // Songs without an address are protected or only in the cloud.
      .filter { it.assetURL != null && !it.protectedAsset }
    albumItems = items.associateBy { it.albumPersistentID.toLong() }
    return items.map {
      Song(
        id = it.persistentID.toLong(),
        title = it.title ?: "Untitled",
        artist = it.artist?.ifBlank { null } ?: UNKNOWN_ARTIST,
        album = it.albumTitle?.ifBlank { null } ?: UNKNOWN_ALBUM,
        albumId = it.albumPersistentID.toLong(),
        track = it.albumTrackNumber.toInt(),
        durationMs = (it.playbackDuration * 1000).toLong(),
        folder = "Music Library",
        addedAt = it.dateAdded.timeIntervalSince1970.toLong(),
        location = it.assetURL!!.absoluteString.orEmpty(),
      )
    }
  }

  override suspend fun cover(albumId: Long): ImageBitmap? = withContext(Dispatchers.IO) {
    coverImage(albumId)?.let(::UIImagePNGRepresentation)?.let { Image.makeFromEncoded(it.toByteArray()).toComposeImageBitmap() }
  }

  /** The cover at the size the screens need. */
  fun coverImage(albumId: Long): UIImage? {
    val size = CGSizeMake(COVER_SIZE.toDouble(), COVER_SIZE.toDouble())
    val full = albumFiles[albumId].orEmpty().firstNotNullOfOrNull { path ->
      AVURLAsset(uRL = NSURL.fileURLWithPath(path), options = null).commonMetadata.filterIsInstance<AVMetadataItem>()
        .firstOrNull { it.commonKey == AVMetadataCommonKeyArtwork }?.dataValue?.let { UIImage(data = it) }
    } ?: albumItems[albumId]?.artwork?.imageWithSize(size) ?: return null
    UIGraphicsBeginImageContextWithOptions(size, true, 1.0)
    full.drawInRect(CGRectMake(0.0, 0.0, COVER_SIZE.toDouble(), COVER_SIZE.toDouble()))
    return UIGraphicsGetImageFromCurrentImageContext().also { UIGraphicsEndImageContext() }
  }

  override fun watch(onChange: () -> Unit) {
    close()
    observers = listOf(
      // Files may have been copied in while the app was away.
      observe(UIApplicationWillEnterForegroundNotification) { onChange() },
      observe(MPMediaLibraryDidChangeNotification) { onChange() },
    )
    MPMediaLibrary.defaultMediaLibrary().beginGeneratingLibraryChangeNotifications()
    MPMediaLibrary.requestAuthorization { status ->
      if (status == MPMediaLibraryAuthorizationStatusAuthorized) platform.darwin.dispatch_async(platform.darwin.dispatch_get_main_queue()) { onChange() }
    }
  }

  override fun close() {
    observers.forEach { NSNotificationCenter.defaultCenter.removeObserver(it) }
    observers = emptyList()
  }
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
  val copy = ByteArray(length.toInt())
  if (copy.isNotEmpty()) copy.usePinned { memcpy(it.addressOf(0), bytes, length) }
  return copy
}
