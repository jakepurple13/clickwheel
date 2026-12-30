package com.programmersbox.clickwheel.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.programmersbox.clickwheel.model.Appearance
import com.programmersbox.clickwheel.model.Repeat
import com.programmersbox.clickwheel.model.Settings
import com.programmersbox.clickwheel.model.Style
import com.programmersbox.clickwheel.model.ThemeColor
import kotlinx.coroutines.flow.first

class SettingsStore(private val store: DataStore<Preferences>) {
  private val theme = stringPreferencesKey("theme")
  private val appearance = stringPreferencesKey("appearance")
  private val style = stringPreferencesKey("style")
  private val fullScreen = booleanPreferencesKey("full_screen")
  private val keepOnTop = booleanPreferencesKey("keep_on_top")
  private val square = booleanPreferencesKey("square")
  private val shuffle = booleanPreferencesKey("shuffle")
  private val repeat = stringPreferencesKey("repeat")
  private val clicker = booleanPreferencesKey("clicker")
  private val haptics = booleanPreferencesKey("haptics")
  private val onTheGo = stringPreferencesKey("on_the_go")

  suspend fun load(): Settings {
    val saved = store.data.first()
    val default = Settings()
    return Settings(
      theme = ThemeColor.entries.firstOrNull { it.name == saved[theme] } ?: default.theme,
      appearance = Appearance.entries.firstOrNull { it.name == saved[appearance] } ?: default.appearance,
      style = Style.entries.firstOrNull { it.name == saved[style] } ?: default.style,
      fullScreen = saved[fullScreen] ?: default.fullScreen,
      keepOnTop = saved[keepOnTop] ?: default.keepOnTop,
      square = saved[square] ?: default.square,
      shuffle = saved[shuffle] ?: default.shuffle,
      repeat = Repeat.entries.firstOrNull { it.name == saved[repeat] } ?: default.repeat,
      clicker = saved[clicker] ?: default.clicker,
      haptics = saved[haptics] ?: default.haptics,
      onTheGo = saved[onTheGo].orEmpty().split(',').mapNotNull(String::toLongOrNull),
    )
  }

  suspend fun save(settings: Settings) {
    store.edit {
      it[theme] = settings.theme.name
      it[appearance] = settings.appearance.name
      it[style] = settings.style.name
      it[fullScreen] = settings.fullScreen
      it[keepOnTop] = settings.keepOnTop
      it[square] = settings.square
      it[shuffle] = settings.shuffle
      it[repeat] = settings.repeat.name
      it[clicker] = settings.clicker
      it[haptics] = settings.haptics
      it[onTheGo] = settings.onTheGo.joinToString(",")
    }
  }
}
