package com.programmersbox.clickwheel.desktop

import com.sun.jna.Callback
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import dev.nucleusframework.core.runtime.NucleusUiThread

/** The few things only macOS itself can do, asked through its Objective-C runtime. Call them on the main thread. */
object MacApp {
  @Suppress("FunctionName") // The names are Apple's.
  private interface ObjC : Library {
    fun objc_getClass(name: String): Pointer
    fun sel_registerName(name: String): Pointer
    fun objc_msgSend(target: Pointer, selector: Pointer): Pointer?
    fun objc_msgSend(target: Pointer, selector: Pointer, argument: Pointer?): Pointer?
    fun object_getClass(target: Pointer): Pointer
    fun class_replaceMethod(type: Pointer, selector: Pointer, method: Reopened, types: String): Pointer?
  }

  private fun interface Reopened : Callback {
    fun invoke(self: Pointer?, selector: Pointer?, app: Pointer?, hasVisibleWindows: Byte): Byte
  }

  private val objc by lazy { Native.load("objc", ObjC::class.java) }
  private val app get() = objc.objc_msgSend(objc.objc_getClass("NSApplication"), selector("sharedApplication"))!!

  /** macOS keeps calling this, so it must never be garbage collected. */
  private var reopened: Reopened? = null

  private fun selector(name: String) = objc.sel_registerName(name)

  fun hide() {
    objc.objc_msgSend(app, selector("hide:"), null)
  }

  fun showAbout() {
    objc.objc_msgSend(app, selector("orderFrontStandardAboutPanel:"), null)
  }

  /** Calls [action] when the user clicks the Dock icon or opens the app again. Nucleus does not pass this on. */
  fun onReopen(action: () -> Unit) {
    val delegate = objc.objc_msgSend(app, selector("delegate")) ?: return
    val method = Reopened { _, _, _, _ ->
      NucleusUiThread.post(action)
      1
    }
    reopened = method
    // Returns a bool, and takes the app and another bool after the two arguments every method has.
    objc.class_replaceMethod(objc.object_getClass(delegate), selector("applicationShouldHandleReopen:hasVisibleWindows:"), method, "c@:@c")
  }
}
