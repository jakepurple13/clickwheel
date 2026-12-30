package com.programmersbox.clickwheel.playback

import com.programmersbox.clickwheel.model.Song
import dev.nucleusframework.media.control.MediaControlEvent
import dev.nucleusframework.media.control.MediaControlService
import dev.nucleusframework.media.control.MediaMetadata
import dev.nucleusframework.media.control.MediaPlaybackState
import dev.nucleusframework.media.control.MediaPlaybackStatus
import java.awt.image.BufferedImage
import java.io.File
import java.io.IOException
import javax.imageio.ImageIO
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Shows the song in the system's media controls and obeys them and the media keys: Now Playing on a Mac,
 * the media flyout on Windows, MPRIS on Linux.
 *
 * @param coverFolder holds the cover of the current song, because the system reads it from a file.
 */
class SystemControls(
  private val scope: CoroutineScope,
  private val coverFolder: File,
  private val cover: suspend (albumId: Long) -> BufferedImage?,
) {
  private var player: QueuePlayer? = null
  private var attached = false
  private var shown: Song? = null
  private var loading: Job? = null

  var onRaise = {}
  var onQuit = {}

  fun connect(player: QueuePlayer) {
    this.player = player
  }

  fun show(now: NowPlaying, song: Song?, positionMs: Long) {
    if (song == null || !MediaControlService.isAvailable()) return
    // Only once something plays, so opening the app does not take the media keys from another player.
    if (!attached) {
      attached = true
      MediaControlService.configure()
      MediaControlService.attach(::obey)
    }
    if (song != shown) {
      shown = song
      describe(song, coverFile = null)
      loading?.cancel()
      loading = scope.launch { saveCover(song.albumId)?.let { describe(song, it) } }
    }
    val status = if (now.isPlaying) MediaPlaybackStatus.PLAYING else MediaPlaybackStatus.PAUSED
    MediaControlService.setPlaybackState(MediaPlaybackState(status, positionMs))
  }

  fun close() {
    loading?.cancel()
    if (attached) MediaControlService.detach()
    attached = false
    coverFolder.deleteRecursively()
  }

  private fun describe(song: Song, coverFile: File?) = MediaControlService.setMetadata(
    MediaMetadata(
      title = song.title,
      artist = song.artist,
      album = song.album,
      // toURI() alone gives "file:/", which Linux does not accept.
      coverUrl = coverFile?.toPath()?.toUri()?.toString(),
      duration = song.durationMs,
    ),
  )

  private suspend fun saveCover(albumId: Long): File? = withContext(Dispatchers.IO) {
    val file = File(coverFolder, "$albumId.png")
    if (file.exists()) return@withContext file
    val image = cover(albumId) ?: return@withContext null
    try {
      coverFolder.deleteRecursively()
      coverFolder.mkdirs()
      file.takeIf { ImageIO.write(image, "png", it) }
    } catch (_: IOException) {
      null
    }
  }

  private fun obey(event: MediaControlEvent) {
    val player = player ?: return
    when (event) {
      MediaControlEvent.Play -> player.resume()
      MediaControlEvent.Pause, MediaControlEvent.Stop -> player.pause()
      MediaControlEvent.Toggle -> player.togglePlaying()
      MediaControlEvent.Next -> player.next()
      MediaControlEvent.Previous -> player.previous()
      is MediaControlEvent.SetPosition -> player.seekTo(event.positionMs.coerceAtLeast(0))
      is MediaControlEvent.SeekBy -> player.seekTo((player.positionMs + event.offsetMs).coerceAtLeast(0))
      MediaControlEvent.Raise -> onRaise()
      MediaControlEvent.Quit -> onQuit()
      else -> Unit
    }
  }
}
