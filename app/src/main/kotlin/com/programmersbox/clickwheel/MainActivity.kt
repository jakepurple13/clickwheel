package com.programmersbox.clickwheel

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.rememberNavBackStack
import com.programmersbox.clickwheel.nav.Route
import com.programmersbox.clickwheel.ui.IpodScreen

class MainActivity : ComponentActivity() {
  private val vm by viewModels<IpodViewModel>()

  private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    vm.refresh()
    // Android stops showing the dialog after two refusals; only app settings can grant it then.
    if (!granted && !shouldShowRequestPermissionRationale(IpodViewModel.MUSIC_PERMISSION) && askedBefore) {
      startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    }
    askedBefore = true
  }
  private var askedBefore = false

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val clear = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
    enableEdgeToEdge(clear, clear)
    askedBefore = savedInstanceState?.getBoolean("asked") ?: false
    if (savedInstanceState == null && !vm.hasPermission) permission.launch(IpodViewModel.MUSIC_PERMISSION)
    setContent {
      val stack = rememberNavBackStack(Route.Main)
      val state = remember(stack) { IpodState(vm, stack) { permission.launch(IpodViewModel.MUSIC_PERMISSION) } }
      IpodScreen(state)
    }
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
