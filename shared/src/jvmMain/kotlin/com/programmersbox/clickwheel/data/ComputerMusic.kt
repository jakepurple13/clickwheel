package com.programmersbox.clickwheel.data

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.programmersbox.clickwheel.MusicSource
import com.programmersbox.clickwheel.model.Song
import dev.nucleusframework.core.runtime.NucleusUiThread
import dev.nucleusframework.fswatcher.FsWatchEvent
import dev.nucleusframework.fswatcher.FsWatchException
import dev.nucleusframework.fswatcher.FsWatcher
import dev.nucleusframework.fswatcher.FsWatchers
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import java.io.IOException
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.bytedeco.ffmpeg.global.avutil
import org.bytedeco.javacv.FFmpegFrameGrabber
import org.bytedeco.javacv.FrameGrabber
import org.bytedeco.javacv.Java2DFrameConverter

/**
 * All the music on a computer.
 *
 * Searching every folder takes a while, so the files found last time are used at once while a new search
 * runs in the background.
 *
 * @param roots where to search.
 * @param musicFolder searched again on every look, because that is where new songs usually go.
 */
class ComputerMusic(private val roots: List<File>, private val musicFolder: File, indexFile: File) : MusicSource {
  private val index = ScanIndex(
    { indexFile.takeIf(File::exists)?.readText() },
    { indexFile.absoluteFile.parentFile.mkdirs(); indexFile.writeText(it) },
  )
  private val looking = Mutex()
  private val searching = Mutex()
  private val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var onChange = {}
  private var searchedAt: TimeMark? = null
  private var watcher: FsWatcher? = null

  /** Files from the latest full search, or from the last run of the app until that is done. */
  @Volatile private var found: Set<File> = index.paths.map(::File).toSet()

  /** A few files of each album, to find its cover in. */
  @Volatile private var albumFiles = emptyMap<Long, List<File>>()

  override val allowed = true
  override val emptyHint = "Copy audio files to this computer, then press the middle button to look again."

  init {
    avutil.av_log_set_level(avutil.AV_LOG_FATAL)
  }

  override suspend fun songs(): List<Song> = withContext(Dispatchers.IO.limitedParallelism(8)) {
    looking.withLock {
      val nearby = findMusic(listOf(musicFolder))
      // With nothing to show meanwhile, wait for the search.
      if (found.isEmpty() && nearby.isEmpty()) search() else searchIfOld()
      val files = (found + nearby).filter(File::isFile)
      val (known, new) = files.partition { index.knows(it.key, it.length(), it.lastModified()) }
      known.forEach { index.keep(it.key) }
      // In parts, so a scan that gets interrupted keeps what it has read.
      withoutCloudOnly(new).chunked(100).forEach { some ->
        some.map { async { it to readTags(it) } }.awaitAll()
          .forEach { (file, tags) -> index.add(file.key, file.length(), file.lastModified(), tags) }
      }
      val songs = files.mapNotNull { file ->
        val tags = index.tags(file.key) ?: return@mapNotNull null
        // Elsewhere, short files are nearly always sound effects from apps and games.
        if (tags.durationMs < SHORTEST_SONG_MS && !file.startsWith(musicFolder)) return@mapNotNull null
        songFrom(file.key, tags, file.lastModified() / 1000, file.path)
      }
      index.finish()
      albumFiles = songs.groupBy({ it.albumId }, { File(it.location) }).mapValues { it.value.take(5) }
      songs
    }
  }

  private suspend fun search() = searching.withLock {
    found = findMusic(roots)
    searchedAt = TimeSource.Monotonic.markNow()
  }

  private fun searchIfOld() {
    if (searching.isLocked || searchedAt?.let { it.elapsedNow() < SEARCH_EVERY } == true) return
    background.launch {
      val before = found
      search()
      if (found != before) NucleusUiThread.post { onChange() }
    }
  }

  private val File.key get() = invariantSeparatorsPath

  /** Returns null when the file holds no readable audio. */
  private fun readTags(file: File): TrackTags? = open(file) { source ->
    if (source.audioChannels == 0) return@open null
    // Ogg keeps tags on the audio stream, other formats on the file.
    val tags = (source.audioMetadata.orEmpty() + source.metadata.orEmpty()).mapKeys { it.key.lowercase() }
    TrackTags(
      title = tags["title"],
      artist = tags["artist"],
      albumArtist = tags["album_artist"] ?: tags["albumartist"],
      album = tags["album"],
      track = trackNumber(tags["track"]),
      durationMs = source.lengthInTime / 1000,
    )
  }

  override suspend fun cover(albumId: Long): ImageBitmap? = coverImage(albumId)?.toComposeImageBitmap()

  /** The cover at the size the screens need. */
  suspend fun coverImage(albumId: Long): BufferedImage? = withContext(Dispatchers.IO) {
    val files = albumFiles[albumId].orEmpty()
    val image = files.firstNotNullOfOrNull(::embeddedCover)
      ?: files.map { it.parentFile }.distinct().firstNotNullOfOrNull(::folderCover)
    image?.fitted()
  }

  private fun embeddedCover(file: File): BufferedImage? = open(file) { source ->
    if (source.imageWidth > 0) Java2DFrameConverter().use { it.convert(source.grabImage()) } else null
  }

  private fun folderCover(folder: File): BufferedImage? {
    val image = folder.listFiles().orEmpty().firstOrNull {
      it.nameWithoutExtension.lowercase() in setOf("cover", "folder", "front") && it.extension.lowercase() in setOf("jpg", "jpeg", "png")
    }
    return try {
      image?.let(ImageIO::read)
    } catch (_: IOException) {
      null
    }
  }

  private fun BufferedImage.fitted(): BufferedImage {
    val scale = minOf(1f, COVER_SIZE / maxOf(width, height).toFloat())
    val small = BufferedImage((width * scale).toInt(), (height * scale).toInt(), BufferedImage.TYPE_INT_ARGB)
    small.createGraphics().apply {
      setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
      drawImage(this@fitted, 0, 0, small.width, small.height, null)
      dispose()
    }
    return small
  }

  private fun <T> open(file: File, use: (FFmpegFrameGrabber) -> T?): T? = try {
    FFmpegFrameGrabber(file).use {
      it.start()
      use(it)
    }
  } catch (_: FrameGrabber.Exception) {
    null
  }

  override fun watch(onChange: () -> Unit) {
    this.onChange = onChange
    if (watcher == null) watcher = watchMusicFolder()
  }

  /** Notices new songs right away. Elsewhere they are found by the next search. */
  private fun watchMusicFolder(): FsWatcher? = try {
    if (!musicFolder.isDirectory || !FsWatchers.isSupported()) null
    else FsWatchers.create().also { watcher ->
      // Start listening before watching, so no early change is missed.
      background.launch(start = CoroutineStart.UNDISPATCHED) {
        watcher.events.filter { it.mayChangeSongs() }.collect { NucleusUiThread.post { onChange() } }
      }
      watcher.watch(musicFolder.toPath())
    }
  } catch (_: FsWatchException) {
    null
  }

  /** Looks for added or removed files. */
  fun check() = onChange()

  override fun close() {
    onChange = {}
    watcher?.close()
    background.cancel()
  }

  private companion object {
    const val SHORTEST_SONG_MS = 30_000
    val SEARCH_EVERY = 10.minutes
  }
}

/** Leaves out changes to other files, such as the notes Finder keeps in every folder. */
private fun FsWatchEvent.mayChangeSongs(): Boolean {
  fun matters(path: Path, folder: Boolean?) = folder != false || isAudio(path)
  return when (this) {
    is FsWatchEvent.Created -> matters(path, isDirectory)
    is FsWatchEvent.Modified -> isDirectory != true && isAudio(path)
    is FsWatchEvent.Removed -> matters(path, isDirectory)
    is FsWatchEvent.Moved -> matters(from, isDirectory) || matters(to, isDirectory)
    else -> true
  }
}
