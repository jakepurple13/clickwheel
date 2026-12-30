package com.programmersbox.clickwheel

import android.content.Context
import android.media.AudioManager
import androidx.core.content.getSystemService
import androidx.datastore.preferences.preferencesDataStore
import com.programmersbox.clickwheel.data.MediaStoreMusic
import com.programmersbox.clickwheel.playback.Media3Player

private val Context.store by preferencesDataStore("settings")

fun androidDevice(context: Context): Device {
  val app = context.applicationContext
  return Device(MediaStoreMusic(app), Media3Player(app), MediaVolume(app), app.store, version(app))
}

private fun version(app: Context) = app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()

/** The phone's own media volume. */
private class MediaVolume(context: Context) : VolumeControl {
  private val audio = context.getSystemService<AudioManager>()!!
  override val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
  override var level: Int
    get() = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
    set(value) {
      if (!audio.isVolumeFixed) audio.setStreamVolume(AudioManager.STREAM_MUSIC, value, 0)
    }
}
