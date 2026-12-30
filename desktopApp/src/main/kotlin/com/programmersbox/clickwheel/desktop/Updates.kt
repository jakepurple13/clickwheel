package com.programmersbox.clickwheel.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.programmersbox.clickwheel.AppUpdates
import dev.nucleusframework.updater.NucleusUpdater
import dev.nucleusframework.updater.UpdateInfo
import dev.nucleusframework.updater.UpdateResult
import dev.nucleusframework.updater.exception.UpdateException
import dev.nucleusframework.updater.provider.GitHubProvider
import java.io.File
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Looks for a new release on GitHub when the app starts and every six hours after that, and downloads it. It is only
 * installed when the user asks, because that restarts the app and stops the music.
 */
class Updates private constructor(test: Boolean) : AppUpdates {
  private val scope: CoroutineScope = MainScope()
  private val updater = NucleusUpdater {
    provider = GitHubProvider(owner = "jakepurple13", repo = "clickwheel")
    executableType = when (ButtonStyle.current) {
      ButtonStyle.Mac -> "zip"
      ButtonStyle.Windows -> "msi"
      ButtonStyle.Linux -> "deb"
    }
    // Releases do not have the block lists that this needs.
    differentialDownload = false
    allowLaunchOverrides = test
  }
  private var checking: Job? = null
  private var download: Pair<String, File>? by mutableStateOf(null)

  override var status by mutableStateOf("")
    private set
  override val ready: String? get() = download?.first

  /** Runs just before the app ends to be replaced. */
  var beforeRestart = {}

  init {
    scope.launch {
      var last = Instant.DISTANT_PAST
      while (isActive) {
        // Compared with the clock, because a delay stands still while the computer sleeps.
        if (Clock.System.now() - last >= 6.hours) {
          last = Clock.System.now()
          check()
        }
        delay(5.minutes)
      }
    }
  }

  override fun act() {
    val (_, file) = download ?: return check()
    beforeRestart()
    updater.installAndRestart(file)
  }

  private fun check() {
    if (checking?.isActive == true) return
    checking = scope.launch {
      if (download == null) status = "Checking…"
      when (val result = updater.checkForUpdates()) {
        is UpdateResult.Available -> if (result.info.version != ready) fetch(result.info)
        UpdateResult.NotAvailable -> if (download == null) status = "Up to Date"
        is UpdateResult.Error -> failed(result.exception)
      }
    }
  }

  private suspend fun fetch(info: UpdateInfo) {
    try {
      updater.downloadUpdate(info).collect { progress ->
        progress.file?.let { download = info.version to it }
        if (download == null) status = "${progress.percent.toInt()}%"
      }
      status = "Restart"
    } catch (e: UpdateException) {
      failed(e)
    }
  }

  /** Tried again at the next check. An update that was already downloaded can still be installed. */
  private fun failed(why: UpdateException) {
    System.err.println("Looking for an update failed: $why")
    status = if (download == null) "Couldn't Check" else "Restart"
  }

  companion object {
    /** Null for a build without a release behind it, and where the app cannot be replaced. */
    fun orNull(): Updates? {
      val mode = System.getProperty("clickwheel.updates") ?: return null
      val launcher = System.getProperty("jpackage.app-path") ?: return null
      return if (canReplace(File(launcher))) Updates(test = mode == "test") else null
    }

    /** A Mac app that still runs from its disk image, or from the hidden copy macOS makes of it, cannot be changed. */
    private fun canReplace(launcher: File): Boolean {
      if (ButtonStyle.current != ButtonStyle.Mac) return true
      val app = generateSequence(launcher) { it.parentFile }.firstOrNull { it.name.endsWith(".app") } ?: return false
      return "/AppTranslocation/" !in app.path && app.canWrite() && app.parentFile.canWrite()
    }
  }
}
