package com.programmersbox.clickwheel.playback

import com.programmersbox.clickwheel.model.Song
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.setActive
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemFailedToPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.AVPlayerItemStatusReadyToPlay
import platform.AVFoundation.currentTime
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.seekToTime
import platform.AVFoundation.volume
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMake
import platform.CoreMedia.CMTimeMakeWithSeconds
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.darwin.NSObjectProtocol

/** Plays with Apple's own player, which also handles songs from the Music library. */
@OptIn(ExperimentalForeignApi::class)
class ApplePlayer : AudioEngine {
  override var onEnd = {}
  override var onError = {}
  private val player = AVPlayer()
  private val scope: CoroutineScope = MainScope()
  private var watching: Job? = null
  private var observers = emptyList<NSObjectProtocol>()

  /** Shown until the player has really moved there. */
  private var seekMs: Long? = null

  override val positionMs: Long
    get() = seekMs ?: CMTimeGetSeconds(player.currentTime()).let { if (it.isNaN()) 0 else (it * 1000).toLong().coerceAtLeast(0) }

  var volume: Float
    get() = player.volume
    set(value) {
      player.volume = value
    }

  override fun load(song: Song) {
    stopWatching()
    player.pause()
    seekMs = null
    val url = if ("://" in song.location) NSURL.URLWithString(song.location) else NSURL.fileURLWithPath(song.location)
    val item = url?.let { AVPlayerItem(uRL = it) }
    player.replaceCurrentItemWithPlayerItem(item)
    watching = scope.launch(Dispatchers.Main) {
      // A file that cannot be opened reports it a moment later.
      while (item != null && item.status != AVPlayerItemStatusReadyToPlay && item.status != AVPlayerItemStatusFailed) delay(50)
      if (item == null || item.status == AVPlayerItemStatusFailed) onError()
    }
    if (item == null) return
    observers = listOf(
      observe(AVPlayerItemDidPlayToEndTimeNotification, item) { onEnd() },
      observe(AVPlayerItemFailedToPlayToEndTimeNotification, item) { onError() },
    )
  }

  override fun play() {
    // Only now, so opening the app does not silence music from another one.
    AVAudioSession.sharedInstance().apply {
      setCategory(AVAudioSessionCategoryPlayback, null)
      setActive(true, null)
    }
    player.play()
  }

  override fun pause() = player.pause()

  override fun seekTo(ms: Long) {
    seekMs = ms
    val exact = CMTimeMake(0, 1)
    player.seekToTime(CMTimeMakeWithSeconds(ms / 1000.0, 1000), exact, exact) { done ->
      if (done && seekMs == ms) seekMs = null
    }
  }

  override fun release() {
    stopWatching()
    player.pause()
    scope.cancel()
  }

  private fun stopWatching() {
    watching?.cancel()
    observers.forEach { NSNotificationCenter.defaultCenter.removeObserver(it) }
    observers = emptyList()
  }
}

internal fun observe(name: String?, source: Any? = null, action: (Map<Any?, *>?) -> Unit): NSObjectProtocol =
  NSNotificationCenter.defaultCenter.addObserverForName(name, source, NSOperationQueue.mainQueue) { action(it?.userInfo) }
