package com.programmersbox.clickwheel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.programmersbox.clickwheel.data.ArtCache
import com.programmersbox.clickwheel.data.SettingsStore
import com.programmersbox.clickwheel.model.Library
import com.programmersbox.clickwheel.model.Settings
import com.programmersbox.clickwheel.model.Song
import com.programmersbox.clickwheel.model.ThemeColor
import com.programmersbox.clickwheel.nav.Route
import com.programmersbox.clickwheel.ui.Power
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class IpodViewModel(val device: Device) : ViewModel() {
  private val store = SettingsStore(device.settings)
  val art = ArtCache { id -> if (id == device.other?.now?.song?.albumId) device.other.cover(id) else device.music.cover(id) }
  val player = device.player

  /** Null until the first scan finishes. */
  var library by mutableStateOf<Library?>(null)
    private set
  var hasPermission by mutableStateOf(device.music.allowed)
    private set

  /** Null until saved settings are read, so the wrong color never flashes. */
  var settings by mutableStateOf<Settings?>(null)
    private set

  /** Kept here so that turning the phone does not start the player again. */
  val power = Power()

  /** Color shown while browsing the Theme page, before it is chosen. */
  var previewTheme by mutableStateOf<ThemeColor?>(null)

  /** Selected row of each open screen. */
  val selection = mutableStateMapOf<Route, Int>()

  var volume by mutableIntStateOf(0)
    private set
  var maxVolume by mutableIntStateOf(device.volume.max)
    private set
  var volumeVisible by mutableStateOf(false)
    private set
  private var hideVolume: Job? = null
  private var scan: Job? = null
  private var scanned: List<Song>? = null

  init {
    device.music.watch { refresh(settleMs = 1000) }
    refresh()
    viewModelScope.launch {
      val saved = store.load()
      settings = saved
      player.connect()
      player.setShuffle(saved.shuffle)
      player.setRepeat(saved.repeat)
    }
  }

  /** Looks for music again. A burst of file changes causes one scan. */
  fun refresh(settleMs: Long = 0) {
    hasPermission = device.music.allowed
    if (!hasPermission) return
    scan?.cancel()
    scan = viewModelScope.launch {
      delay(settleMs)
      art.retryMissing()
      val songs = device.music.songs()
      if (songs == scanned) return@launch
      scanned = songs
      library = withContext(Dispatchers.Default) {
        // Group everything here so the first visit to a menu does no work on the main thread.
        Library(songs).also { it.albums; it.artists; it.folders; it.recentlyAdded }
      }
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
  fun changeVolume(steps: Int, of: VolumeControl = device.volume): Boolean {
    val before = of.level
    of.level = (before + steps).coerceIn(0, of.max)
    maxVolume = of.max
    volume = of.level
    volumeVisible = true
    hideVolume?.cancel()
    hideVolume = viewModelScope.launch {
      delay(1300)
      volumeVisible = false
    }
    return volume != before
  }

  override fun onCleared() {
    device.music.close()
    player.release()
  }
}
