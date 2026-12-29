package com.programmersbox.clickwheel.playback

import android.app.PendingIntent
import android.content.ContentUris
import android.content.Intent
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ShuffleOrder
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.programmersbox.clickwheel.MainActivity
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlin.random.Random

/** Owns the player, so music continues while the app is in the background. */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
  private var session: MediaSession? = null

  override fun onCreate() {
    super.onCreate()
    val player = ExoPlayer.Builder(this)
      .setAudioAttributes(
        AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
        /* handleAudioFocus = */ true,
      )
      .setHandleAudioBecomingNoisy(true)
      .setWakeMode(C.WAKE_MODE_LOCAL)
      .build()
    player.addListener(SkipBrokenFiles(player))
    val shuffle = StartShuffleHere(player)
    player.addListener(shuffle)
    val openApp = PendingIntent.getActivity(
      this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
    )
    session = MediaSession.Builder(this, player).setSessionActivity(openApp).setCallback(ResolveSongs(shuffle)).build()
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

  override fun onDestroy() {
    session?.run {
      player.release()
      release()
    }
    session = null
    super.onDestroy()
  }

  /** The app sends song ids; the file address is filled in here. */
  private class ResolveSongs(private val shuffle: StartShuffleHere) : MediaSession.Callback {
    override fun onSetMediaItems(
      mediaSession: MediaSession,
      controller: MediaSession.ControllerInfo,
      mediaItems: MutableList<MediaItem>,
      startIndex: Int,
      startPositionMs: Long,
    ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
      shuffle.newQueue = true
      return super.onSetMediaItems(mediaSession, controller, mediaItems, startIndex, startPositionMs)
    }

    override fun onAddMediaItems(
      mediaSession: MediaSession,
      controller: MediaSession.ControllerInfo,
      mediaItems: MutableList<MediaItem>,
    ): ListenableFuture<MutableList<MediaItem>> = Futures.immediateFuture(
      mediaItems.mapNotNull { item ->
        val id = item.mediaId.toLongOrNull() ?: return@mapNotNull null
        item.buildUpon()
          .setUri(ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id))
          .build()
      }.toMutableList(),
    )
  }

  /**
   * Puts the current song first in the shuffled order. Otherwise it lands at a random place,
   * and every song before that place would never be played.
   */
  private class StartShuffleHere(private val player: ExoPlayer) : Player.Listener {
    var newQueue = false

    override fun onTimelineChanged(timeline: Timeline, reason: Int) {
      if (!newQueue || timeline.isEmpty) return
      newQueue = false
      reorder()
    }

    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
      if (shuffleModeEnabled) reorder()
    }

    private fun reorder() {
      if (player.mediaItemCount == 0) return
      val current = player.currentMediaItemIndex
      val order = listOf(current) + (0 until player.mediaItemCount).filter { it != current }.shuffled()
      player.setShuffleOrder(ShuffleOrder.DefaultShuffleOrder(order.toIntArray(), Random.nextLong()))
    }
  }

  /** Skips files that were deleted or cannot be read, and stops once nothing in the queue plays. */
  private class SkipBrokenFiles(private val player: Player) : Player.Listener {
    private var failures = 0

    override fun onIsPlayingChanged(isPlaying: Boolean) {
      if (isPlaying) failures = 0
    }

    override fun onPlayerError(error: PlaybackException) {
      failures++
      if (failures < player.mediaItemCount && player.hasNextMediaItem()) {
        player.seekToNextMediaItem()
        player.prepare()
      } else {
        failures = 0
        player.pause()
      }
    }
  }
}
