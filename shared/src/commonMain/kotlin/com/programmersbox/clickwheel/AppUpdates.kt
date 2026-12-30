package com.programmersbox.clickwheel

/** New versions of the app, where it can replace itself. */
interface AppUpdates {
  /** A few words for Settings, such as "Up to Date". Backed by Compose state. */
  val status: String

  /** The version that is downloaded and waits for a restart, or null. Backed by Compose state. */
  val ready: String?

  /** Restarts into the new version when one is ready. Otherwise looks for one. */
  fun act()
}
