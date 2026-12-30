package com.programmersbox.clickwheel.playback

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.decodeToImageBitmap
import com.programmersbox.clickwheel.VolumeControl
import com.programmersbox.clickwheel.isMac
import com.programmersbox.clickwheel.isWindows
import com.programmersbox.clickwheel.model.Song
import java.io.File
import java.io.IOException
import java.util.Base64
import kotlin.concurrent.thread
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One line from the helper. See now-playing.m and now-playing.cpp. Times are in seconds. */
@Serializable
internal data class HelperMessage(
  val kind: String,
  val pid: Long = 0,
  val app: String = "",
  val title: String = "",
  val artist: String = "",
  val album: String = "",
  val duration: Double = 0.0,
  val elapsed: Double = 0.0,
  /** When [elapsed] was true, counted from 1970. */
  val since: Double = 0.0,
  val rate: Double = 0.0,
  val playing: Boolean = false,
  val coverId: Long = 0,
  /** Only sent when it changes. */
  val cover: String? = null,
  val volume: Double = -1.0,
) {
  fun positionMs(nowMs: Long): Long {
    val passed = if (playing) (nowMs / 1000.0 - since).coerceAtLeast(0.0) * (if (rate > 0) rate else 1.0) else 0.0
    val at = ((elapsed + passed) * 1000).toLong().coerceAtLeast(0)
    return if (duration > 0) at.coerceAtMost((duration * 1000).toLong()) else at
  }

  /** Players such as Spotify leave the cover out for a moment when a song pauses or starts over. */
  fun withCoverOf(before: HelperMessage?): HelperMessage {
    val same = before != null && app == before.app && title == before.title && artist == before.artist && album == before.album
    return if (coverId == 0L && same) copy(coverId = before.coverId) else this
  }

  fun toSong(): OtherSong {
    val id = listOf(app, title, artist, album).hashCode().toLong()
    val song = Song(id, title, artist, album, albumId = if (coverId != 0L) coverId else id, durationMs = (duration * 1000).toLong())
    return OtherSong(app.ifEmpty { "another app" }, song, playing)
  }

  companion object {
    private val json = Json { ignoreUnknownKeys = true }
    fun parse(line: String): HelperMessage? = try {
      json.decodeFromString<HelperMessage>(line)
    } catch (_: IllegalArgumentException) {
      null
    }
  }
}

/**
 * A small helper asks the system what other apps play. It writes a line for every change and reads commands.
 *
 * macOS answers only programs signed by Apple. Its own Perl is one, so that runs the helper. If a macOS update stops this,
 * nothing ever seems to play. Windows answers everyone, and there the helper is a program beside the app.
 *
 * @param onMain runs a block on the main thread.
 */
class DesktopOtherPlayer(private val onMain: (() -> Unit) -> Unit) : OtherPlayer {
  private var process: Process? = null
  private var last by mutableStateOf<HelperMessage?>(null)
  private var lastCover: Pair<Long, ImageBitmap>? = null
  private var loudness = -1.0

  override val now: OtherSong? get() = last?.toSong()
  override val positionMs: Long get() = last?.positionMs(System.currentTimeMillis()) ?: 0

  override val volume = object : VolumeControl {
    override val max = 16
    override var level: Int
      get() = (loudness.coerceAtLeast(0.0) * max).roundToInt()
      set(value) {
        if (loudness < 0) return
        loudness = value / max.toDouble()
        send("volume $loudness")
      }
  }

  fun start() {
    thread(isDaemon = true, name = "other-apps") {
      try {
        if (isMac) runMacHelper() else windowsHelper?.let { listen(listOf(it.path)) }
      } catch (_: IOException) {
        // Without the helper there is nothing to show.
      }
    }
  }

  private fun runMacHelper() {
    val helper = File.createTempFile("clickwheel", ".dylib")
    try {
      val source = DesktopOtherPlayer::class.java.getResourceAsStream("/now-playing.dylib") ?: return
      source.use { from -> helper.outputStream().use(from::copyTo) }
      // Loaded by the first line. Waiting for the end would leave the file behind, because the app does not wait for this thread.
      listen(listOf("/usr/bin/perl", "-e", LOAD, helper.path)) { helper.delete() }
    } finally {
      helper.delete()
    }
  }

  private fun listen(command: List<String>, onLine: () -> Unit = {}) {
    val started = ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start()
    onMain { process = started }
    val own = ProcessHandle.current().pid()
    started.inputStream.bufferedReader().forEachLine { line ->
      onLine()
      val message = HelperMessage.parse(line) ?: return@forEachLine
      val cover = message.cover?.let(::decode)
      onMain {
        when {
          message.kind == "volume" -> loudness = message.volume
          // Clickwheel is a player too, but its own songs are on its own screen.
          message.kind != "song" || message.pid == own -> last = null
          else -> {
            if (cover != null) lastCover = message.coverId to cover
            last = message.copy(cover = null).withCoverOf(last)
          }
        }
      }
    }
    onMain { last = null }
  }

  private fun decode(cover: String): ImageBitmap? = try {
    Base64.getDecoder().decode(cover).decodeToImageBitmap()
  } catch (_: Exception) {
    // Another app chose this data. A broken picture only means there is no cover.
    null
  }

  override fun cover(albumId: Long): ImageBitmap? = lastCover?.takeIf { it.first == albumId }?.second
  override fun togglePlaying() = send("toggle")
  override fun next() = send("next")
  override fun previous() = send("previous")

  override fun seekTo(ms: Long) {
    send("seek ${ms / 1000.0}")
    // Show the new place at once instead of after the other app has answered.
    last = last?.copy(elapsed = ms / 1000.0, since = System.currentTimeMillis() / 1000.0)
  }

  /** The helper ends by itself when its input closes, also when this app crashes. */
  fun close() {
    process?.destroy()
  }

  private fun send(command: String) {
    val out = process?.outputStream ?: return
    try {
      out.write("$command\n".toByteArray())
      out.flush()
    } catch (_: IOException) {
      // The helper is gone, so there is nothing to control.
    }
  }

  companion object {
    private val windowsHelper = System.getProperty("compose.application.resources.dir")?.let { File(it, "now-playing.exe") }

    /** Not on Linux, and not on Windows when the app was built without the helper. */
    val isAvailable get() = isMac || isWindows && windowsHelper?.isFile == true

    private const val LOAD = "require DynaLoader; my \$l = DynaLoader::dl_load_file(\$ARGV[0], 0) or exit 1; " +
      "my \$s = DynaLoader::dl_find_symbol(\$l, 'clickwheel_run') or exit 1; " +
      "DynaLoader::dl_install_xsub('main::run', \$s); main::run();"
  }
}
