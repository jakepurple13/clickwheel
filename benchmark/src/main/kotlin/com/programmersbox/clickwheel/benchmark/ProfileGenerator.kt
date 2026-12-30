package com.programmersbox.clickwheel.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Records which code the app uses, so Android can compile it at install time. Needs a few songs on the device. */
@RunWith(AndroidJUnit4::class)
class ProfileGenerator {
  @get:Rule val rule = BaselineProfileRule()

  /** Also decides which classes go first in the app's file, where they load fastest. */
  @Test fun startup() = rule.collect(targetApp, includeInStartupProfile = true) {
    allowMusic()
    start()
  }

  @Test fun browseAndPlay() = rule.collect(targetApp) {
    allowMusic()
    start()
    openSongs()
    turnWheel(3)
    turnWheel(-3)
    find(By.desc("Select")).click()
    Thread.sleep(1500)
    turnWheel(1)
    find(By.desc("Next song")).click()
    Thread.sleep(1000)
    find(By.desc("Play or pause")).click()
    repeat(3) {
      find(By.desc("Menu, go back")).click()
      Thread.sleep(600)
    }
  }
}
