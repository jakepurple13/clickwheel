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
import com.programmersbox.clickwheel.data.MediaStoreMusic
import com.programmersbox.clickwheel.model.Repeat
import com.programmersbox.clickwheel.model.Song
import kotlinx.coroutines.guava.await

/** The app's side of the player. All calls must come from the main thread. */
class Media3Player(private val context: Context) : MusicPlayer {
  private var controller: MediaController? = null

  override var now by mutableStateOf(NowPlaying())
    private set

  override val positionMs: Long get() = controller?.currentPosition ?: 0

  override suspend fun connect() {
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

  override fun play(songs: List<Song>, start: Int) {
    val player = controller ?: return
    player.setMediaItems(songs.map(::mediaItem), start, 0)
    player.prepare()
    player.play()
  }

  override fun togglePlaying() {
    val player = controller ?: return
    if (player.mediaItemCount == 0) return
    if (now.isPlaying) return player.pause()
    if (player.playbackState == Player.STATE_IDLE) player.prepare()
    if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition(0)
    player.play()
  }

  override fun next() {
    controller?.seekToNext()
  }

  override fun previous() {
    controller?.seekToPrevious()
  }

  override fun seekTo(ms: Long) {
    controller?.seekTo(ms)
  }

  override fun setShuffle(on: Boolean) {
    controller?.shuffleModeEnabled = on
  }

  override fun setRepeat(repeat: Repeat) {
    controller?.repeatMode = when (repeat) {
      Repeat.Off -> Player.REPEAT_MODE_OFF
      Repeat.One -> Player.REPEAT_MODE_ONE
      Repeat.All -> Player.REPEAT_MODE_ALL
    }
  }

  override fun release() {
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
        .setArtworkUri(MediaStoreMusic.artUri(song.albumId))
        .build(),
    )
    .build()
}
