package com.programmersbox.clickwheel.playback

import com.programmersbox.clickwheel.model.Song
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import platform.AVFAudio.AVAudioSessionInterruptionNotification
import platform.AVFAudio.AVAudioSessionInterruptionOptionKey
import platform.AVFAudio.AVAudioSessionInterruptionOptionShouldResume
import platform.AVFAudio.AVAudioSessionInterruptionTypeBegan
import platform.AVFAudio.AVAudioSessionInterruptionTypeKey
import platform.AVFAudio.AVAudioSessionRouteChangeNotification
import platform.AVFAudio.AVAudioSessionRouteChangeReasonKey
import platform.AVFAudio.AVAudioSessionRouteChangeReasonOldDeviceUnavailable
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSNumber
import platform.MediaPlayer.MPChangePlaybackPositionCommandEvent
import platform.MediaPlayer.MPMediaItemArtwork
import platform.MediaPlayer.MPMediaItemPropertyAlbumTitle
import platform.MediaPlayer.MPMediaItemPropertyArtist
import platform.MediaPlayer.MPMediaItemPropertyArtwork
import platform.MediaPlayer.MPMediaItemPropertyPlaybackDuration
import platform.MediaPlayer.MPMediaItemPropertyTitle
import platform.MediaPlayer.MPNowPlayingInfoCenter
import platform.MediaPlayer.MPNowPlayingInfoPropertyElapsedPlaybackTime
import platform.MediaPlayer.MPNowPlayingInfoPropertyPlaybackRate
import platform.MediaPlayer.MPRemoteCommand
import platform.MediaPlayer.MPRemoteCommandCenter
import platform.MediaPlayer.MPRemoteCommandEvent
import platform.MediaPlayer.MPRemoteCommandHandlerStatusSuccess
import platform.UIKit.UIImage

/** Shows the song on the lock screen and Control Center, and obeys their buttons, headphones and phone calls. */
@OptIn(ExperimentalForeignApi::class)
class LockScreen(private val scope: CoroutineScope, private val cover: suspend (Long) -> UIImage?) {
  private var artwork: Pair<Long, MPMediaItemArtwork>? = null
  private var loading: Job? = null
  private var interrupted = false

  fun connect(player: QueuePlayer) {
    val center = MPRemoteCommandCenter.sharedCommandCenter()
    center.playCommand.on { player.resume() }
    center.pauseCommand.on { player.pause() }
    center.togglePlayPauseCommand.on { player.togglePlaying() }
    center.nextTrackCommand.on { player.next() }
    center.previousTrackCommand.on { player.previous() }
    center.changePlaybackPositionCommand.on {
      (it as? MPChangePlaybackPositionCommandEvent)?.let { move -> player.seekTo((move.positionTime * 1000).toLong()) }
    }
    observe(AVAudioSessionInterruptionNotification) { info ->
      if (info.number(AVAudioSessionInterruptionTypeKey) == AVAudioSessionInterruptionTypeBegan) {
        interrupted = player.now.isPlaying
        player.pause()
      } else {
        val resume = (info.number(AVAudioSessionInterruptionOptionKey) ?: 0u) and AVAudioSessionInterruptionOptionShouldResume != 0uL
        if (interrupted && resume) player.resume()
        interrupted = false
      }
    }
    // Pulling out headphones must not continue the music out loud.
    observe(AVAudioSessionRouteChangeNotification) { info ->
      if (info.number(AVAudioSessionRouteChangeReasonKey) == AVAudioSessionRouteChangeReasonOldDeviceUnavailable) player.pause()
    }
  }

  fun show(now: NowPlaying, song: Song?, positionMs: Long) {
    if (song == null) return
    val info = mutableMapOf<Any?, Any?>(
      MPMediaItemPropertyTitle to song.title,
      MPMediaItemPropertyArtist to song.artist,
      MPMediaItemPropertyAlbumTitle to song.album,
      MPMediaItemPropertyPlaybackDuration to song.durationMs / 1000.0,
      MPNowPlayingInfoPropertyElapsedPlaybackTime to positionMs / 1000.0,
      MPNowPlayingInfoPropertyPlaybackRate to if (now.isPlaying) 1.0 else 0.0,
    )
    val ready = artwork?.takeIf { it.first == song.albumId }?.second
    if (ready != null) info[MPMediaItemPropertyArtwork] = ready else loadArtwork(song)
    MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = info
  }

  private fun loadArtwork(song: Song) {
    loading?.cancel()
    loading = scope.launch {
      val image = cover(song.albumId) ?: return@launch
      val made = MPMediaItemArtwork(boundsSize = CGSizeMake(512.0, 512.0)) { image }
      artwork = song.albumId to made
      val center = MPNowPlayingInfoCenter.defaultCenter()
      center.nowPlayingInfo = center.nowPlayingInfo.orEmpty() + (MPMediaItemPropertyArtwork to made)
    }
  }

  private fun MPRemoteCommand.on(action: (MPRemoteCommandEvent?) -> Unit) {
    enabled = true
    addTargetWithHandler {
      action(it)
      MPRemoteCommandHandlerStatusSuccess
    }
  }

  private fun Map<Any?, *>?.number(key: String?) = (this?.get(key) as? NSNumber)?.unsignedLongValue
}
