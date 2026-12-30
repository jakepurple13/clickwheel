package com.programmersbox.clickwheel.benchmark

import android.graphics.Point
import android.os.Build
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

val targetApp: String get() = InstrumentationRegistry.getArguments().getString("targetAppId") ?: error("Run this through Gradle")

fun MacrobenchmarkScope.allowMusic() {
  val permission = if (Build.VERSION.SDK_INT >= 33) "READ_MEDIA_AUDIO" else "READ_EXTERNAL_STORAGE"
  device.executeShellCommand("pm grant $packageName android.permission.$permission")
}

/** A cold start to the end of the startup animation. */
fun MacrobenchmarkScope.start() {
  startActivityAndWait()
  Thread.sleep(2200)
}

fun MacrobenchmarkScope.openSongs() {
  find(By.text("Music")).click()
  find(By.text("Songs")).click()
  Thread.sleep(700)
}

/** Circles the wheel with one finger. A negative number of [turns] goes back up. */
fun MacrobenchmarkScope.turnWheel(turns: Int) {
  val middle = find(By.desc("Select")).visibleCenter
  val top = find(By.desc("Menu, go back")).visibleCenter
  val radius = hypot((top.x - middle.x).toDouble(), (top.y - middle.y).toDouble())
  val steps = 24 * kotlin.math.abs(turns)
  val path = Array(steps + 1) {
    val angle = 2 * PI * it * turns / steps
    Point((middle.x + radius * sin(angle)).toInt(), (middle.y - radius * cos(angle)).toInt())
  }
  device.swipe(path, 3)
}

fun MacrobenchmarkScope.find(selector: BySelector): UiObject2 =
  device.wait(Until.findObject(selector), 5000) ?: error("Not on screen: $selector")
