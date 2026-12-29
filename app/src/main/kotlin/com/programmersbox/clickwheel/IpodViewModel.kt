package com.programmersbox.clickwheel

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.getSystemService
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.programmersbox.clickwheel.data.ArtCache
import com.programmersbox.clickwheel.data.SettingsStore
import com.programmersbox.clickwheel.data.loadLibrary
import com.programmersbox.clickwheel.model.Library
import com.programmersbox.clickwheel.model.Settings
import com.programmersbox.clickwheel.model.ThemeColor
import com.programmersbox.clickwheel.nav.Route
import com.programmersbox.clickwheel.playback.PlayerConnection
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class IpodViewModel(private val app: Application) : AndroidViewModel(app) {
  private val store = SettingsStore(app)
  private val audio = app.getSystemService<AudioManager>()!!
  val art = ArtCache(app)
  val player = PlayerConnection(app)

  /** Null until the first scan finishes. */
  var library by mutableStateOf<Library?>(null)
    private set
  var hasPermission by mutableStateOf(checkPermission())
    private set

  /** Null until saved settings are read, so the wrong color never flashes. */
  var settings by mutableStateOf<Settings?>(null)
    private set

  /** Color shown while browsing the Theme page, before it is chosen. */
  var previewTheme by mutableStateOf<ThemeColor?>(null)

  /** Selected row of each open screen. */
  val selection = mutableStateMapOf<Route, Int>()

  var volume by mutableIntStateOf(0)
    private set
  val maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
  var volumeVisible by mutableStateOf(false)
    private set
  private var hideVolume: Job? = null
  private var scan: Job? = null

  private val mediaObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
    override fun onChange(selfChange: Boolean) = refresh(settleMs = 1000)
  }

  init {
    app.contentResolver.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, mediaObserver)
    refresh()
    viewModelScope.launch {
      val saved = store.load()
      settings = saved
      player.connect()
      player.setShuffle(saved.shuffle)
      player.setRepeat(saved.repeat)
    }
  }

  /** Rescans the phone's music. A burst of file changes causes one scan. */
  fun refresh(settleMs: Long = 0) {
    hasPermission = checkPermission()
    if (!hasPermission) return
    scan?.cancel()
    scan = viewModelScope.launch {
      delay(settleMs)
      art.retryMissing()
      library = loadLibrary(app)
    }
  }

  fun update(change: (Settings) -> Settings) {
    val old = settings ?: return
    val new = change(old)
    if (new == old) return
    settings = new
    if (new.shuffle != old.shuffle) player.setShuffle(new.shuffle)
    if (new.repeat != old.repeat) player.setRepeat(new.repeat)
    viewModelScope.launch { store.save(new) }
  }

  /** Returns false when the volume was already at its limit. */
  fun changeVolume(steps: Int): Boolean {
    val before = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
    if (!audio.isVolumeFixed) {
      audio.setStreamVolume(AudioManager.STREAM_MUSIC, (before + steps).coerceIn(0, maxVolume), 0)
    }
    volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
    volumeVisible = true
    hideVolume?.cancel()
    hideVolume = viewModelScope.launch {
      delay(1300)
      volumeVisible = false
    }
    return volume != before
  }

  private fun checkPermission() =
    app.checkSelfPermission(MUSIC_PERMISSION) == PackageManager.PERMISSION_GRANTED

  override fun onCleared() {
    app.contentResolver.unregisterContentObserver(mediaObserver)
    player.release()
  }

  companion object {
    val MUSIC_PERMISSION =
      if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
  }
}
