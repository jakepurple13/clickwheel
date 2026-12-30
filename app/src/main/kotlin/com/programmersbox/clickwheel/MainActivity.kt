package com.programmersbox.clickwheel

import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Point
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.programmersbox.clickwheel.data.MUSIC_PERMISSION
import com.programmersbox.clickwheel.ui.IpodScreen
import com.programmersbox.clickwheel.ui.needsSquare

class MainActivity : ComponentActivity() {
  private val vm by viewModels<IpodViewModel> {
    viewModelFactory { initializer { IpodViewModel(androidDevice(applicationContext)) } }
  }

  private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    vm.refresh()
    // Android stops showing the dialog after two refusals; only app settings can grant it then.
    if (!granted && !shouldShowRequestPermissionRationale(MUSIC_PERMISSION) && askedBefore) {
      startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    }
    askedBefore = true
  }
  private var askedBefore = false

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (!isSmallScreen()) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    val clear = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
    enableEdgeToEdge(clear, clear)
    askedBefore = savedInstanceState?.getBoolean("asked") ?: false
    if (savedInstanceState == null && !vm.hasPermission) permission.launch(MUSIC_PERMISSION)
    setContent {
      // Tells Android, and the benchmarks, when the music is really there.
      ReportDrawnWhen { vm.settings != null && (vm.library != null || !vm.hasPermission) }
      IpodScreen(rememberIpodState(vm) { permission.launch(MUSIC_PERMISSION) })
    }
  }

  /** True on screens like the outside of a flip phone. Locked to portrait there, the app would only get a narrow strip. */
  private fun isSmallScreen(): Boolean {
    val size = Point()
    @Suppress("DEPRECATION") windowManager.defaultDisplay.getRealSize(size)
    val density = resources.displayMetrics.density
    return needsSquare((minOf(size.x, size.y) / density).dp, (maxOf(size.x, size.y) / density).dp)
  }

  override fun onSaveInstanceState(outState: Bundle) {
    super.onSaveInstanceState(outState)
    outState.putBoolean("asked", askedBefore)
  }

  override fun onStart() {
    super.onStart()
    // Permission may have been granted in system settings while the app was away.
    if (!vm.hasPermission) vm.refresh()
  }
}
