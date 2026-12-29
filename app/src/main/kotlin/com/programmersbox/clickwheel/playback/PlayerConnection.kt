package com.programmersbox.clickwheel.playback

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.programmersbox.clickwheel.data.ArtCache
import com.programmersbox.clickwheel.model.Repeat
import com.programmersbox.clickwheel.model.Song
import kotlinx.coroutines.guava.await

data class NowPlaying(
  val songId: Long? = null,
  val isPlaying: Boolean = false,
  val index: Int = 0,
  val count: Int = 0,
)

/** The app's side of the player. All calls must come from the main thread. */
class PlayerConnection(private val context: Context) {
  private var controller: MediaController? = null

  var now by mutableStateOf(NowPlaying())
    private set

  val positionMs: Long get() = controller?.currentPosition ?: 0

  suspend fun connect() {
    val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
    val connected = MediaController.Builder(context, token).buildAsync().await()
    controller = connected
    connected.addListener(object : Player.Listener {
      override fun onEvents(player: Player, events: Player.Events) = read(player)
    })
    read(connected)
  }

  private fun read(player: Player) {
    now = NowPlaying(
      songId = player.currentMediaItem?.mediaId?.toLongOrNull(),
      isPlaying = player.playWhenReady && player.playbackState != Player.STATE_ENDED && player.playbackState != Player.STATE_IDLE,
      index = player.currentMediaItemIndex,
      count = player.mediaItemCount,
    )
  }

  fun play(songs: List<Song>, start: Int) {
    val player = controller ?: return
    player.setMediaItems(songs.map(::mediaItem), start, 0)
    player.prepare()
    player.play()
  }

  fun togglePlaying() {
    val player = controller ?: return
    if (player.mediaItemCount == 0) return
    if (now.isPlaying) return player.pause()
    if (player.playbackState == Player.STATE_IDLE) player.prepare()
    if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition(0)
    player.play()
  }

  fun next() = controller?.seekToNext()

  /** Restarts the song, or goes to the one before when it has only just begun. */
  fun previous() = controller?.seekToPrevious()

  fun seekTo(ms: Long) = controller?.seekTo(ms)

  fun setShuffle(on: Boolean) {
    controller?.shuffleModeEnabled = on
  }

  fun setRepeat(repeat: Repeat) {
    controller?.repeatMode = when (repeat) {
      Repeat.Off -> Player.REPEAT_MODE_OFF
      Repeat.One -> Player.REPEAT_MODE_ONE
      Repeat.All -> Player.REPEAT_MODE_ALL
    }
  }

  fun release() {
    controller?.release()
    controller = null
  }

  private fun mediaItem(song: Song) = MediaItem.Builder()
    .setMediaId(song.id.toString())
    .setMediaMetadata(
      MediaMetadata.Builder()
        .setTitle(song.title)
        .setArtist(song.artist)
        .setAlbumTitle(song.album)
        .setArtworkUri(ArtCache.artUri(song.albumId))
        .build(),
    )
    .build()
}
