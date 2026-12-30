package com.programmersbox.clickwheel.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingGfxInfoMetric
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Each test runs with and without the profile, to show what it is worth. Nothing here plays music. */
@RunWith(AndroidJUnit4::class)
class Benchmarks {
  @get:Rule val rule = MacrobenchmarkRule()

  private val profiled = CompilationMode.Partial(BaselineProfileMode.Require)

  @Test fun startupPlain() = startup(CompilationMode.None())
  @Test fun startupProfiled() = startup(profiled)
  @Test fun scrollPlain() = scroll(CompilationMode.None())
  @Test fun scrollProfiled() = scroll(profiled)

  /** Frames cover the startup animation. */
  private fun startup(compiled: CompilationMode) = rule.measureRepeated(
    packageName = targetApp,
    metrics = listOf(StartupTimingMetric(), FrameTimingMetric()),
    compilationMode = compiled,
    startupMode = StartupMode.COLD,
    iterations = 10,
    setupBlock = { allowMusic(); pressHome() },
  ) { start() }

  /** Counted by Android itself. On some phones a trace misses the frames of an app that was already open. */
  @OptIn(ExperimentalMetricApi::class)
  private fun scroll(compiled: CompilationMode) = rule.measureRepeated(
    packageName = targetApp,
    metrics = listOf(FrameTimingGfxInfoMetric()),
    compilationMode = compiled,
    iterations = 5,
    setupBlock = { allowMusic(); killProcess(); start(); openSongs() },
  ) {
    turnWheel(3)
    turnWheel(-3)
  }
}
