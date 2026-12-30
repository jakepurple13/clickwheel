package com.programmersbox.clickwheel.nav

import com.programmersbox.clickwheel.isMac

internal actual val otherAppsTitle = "On This " + if (isMac) "Mac" else "PC"
