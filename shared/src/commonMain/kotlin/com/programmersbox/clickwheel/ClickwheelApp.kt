package com.programmersbox.clickwheel

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.savedstate.serialization.SavedStateConfiguration
import com.programmersbox.clickwheel.nav.Route
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclassesOfSealed

/** Lets the open screens be saved and restored on platforms without reflection. */
@OptIn(ExperimentalSerializationApi::class)
private val RouteSaving = SavedStateConfiguration {
  serializersModule = SerializersModule {
    polymorphic(NavKey::class) { subclassesOfSealed<Route>() }
  }
}

@Composable
fun rememberIpodState(vm: IpodViewModel, requestPermission: () -> Unit = {}): IpodState {
  val stack = rememberNavBackStack(RouteSaving, Route.Main)
  return remember(vm, stack) { IpodState(vm, stack, requestPermission) }
}
