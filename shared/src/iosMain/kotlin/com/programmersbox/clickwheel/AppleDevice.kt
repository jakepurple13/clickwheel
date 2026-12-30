package com.programmersbox.clickwheel

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeUIViewController
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import com.programmersbox.clickwheel.data.AppleMusicSource
import com.programmersbox.clickwheel.data.directory
import com.programmersbox.clickwheel.playback.ApplePlayer
import com.programmersbox.clickwheel.playback.LockScreen
import com.programmersbox.clickwheel.playback.QueuePlayer
import com.programmersbox.clickwheel.ui.IpodScreen
import com.programmersbox.clickwheel.ui.onSystemBars
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.withContext
import okio.Path.Companion.toPath
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSBundle
import platform.UIKit.UIViewController

private fun appleDevice(): Device {
  val music = AppleMusicSource()
  val engine = ApplePlayer()
  val lockScreen = LockScreen(MainScope()) { withContext(Dispatchers.IO) { music.coverImage(it) } }
  val player = QueuePlayer(engine) { now, song -> lockScreen.show(now, song, engine.positionMs) }
  lockScreen.connect(player)
  return Device(
    music = music,
    player = player,
    volume = AppVolume(engine),
    settings = PreferenceDataStoreFactory.createWithPath {
      "${directory(NSApplicationSupportDirectory)}/settings.preferences_pb".toPath()
    },
    version = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: "",
  )
}

/** Apps cannot change the iPhone's own volume, so this is the app's loudness below it. */
private class AppVolume(private val engine: ApplePlayer) : VolumeControl {
  override val max = 16
  override var level = max
    set(value) {
      field = value
      // Squared, because hearing is not linear: half way should sound about half as loud.
      engine.volume = (value / max.toFloat()).let { it * it }
    }
}

/**
 * The whole app, for the Xcode project to show.
 *
 * @param onBars receives whether to hide the status bar, and whether its icons sit on a dark body.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Suppress("FunctionName", "unused") // Called from Swift.
fun MainViewController(onBars: (hidden: Boolean, dark: Boolean) -> Unit): UIViewController {
  onSystemBars = onBars
  // An opaque view flashes white before the first frame. This one shows the black behind it.
  return ComposeUIViewController(configure = { opaque = false }) {
    val vm = viewModel { IpodViewModel(appleDevice()) }
    // The wheel reaches the screen edge, where a back swipe would interrupt scrolling. An owner of its own
    // keeps the screens from listening for that swipe, and MENU goes back instead.
    val noBackSwipe = rememberNavigationEventDispatcherOwner(parent = null)
    CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides noBackSwipe) {
      IpodScreen(rememberIpodState(vm))
    }
  }
}
