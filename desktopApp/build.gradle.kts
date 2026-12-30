import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.compose.multiplatform)
  alias(libs.plugins.compose.compiler)
}

kotlin {
  // Packaging needs a full JDK with jpackage.
  jvmToolchain {
    languageVersion = JavaLanguageVersion.of(21)
    vendor = JvmVendorSpec.AMAZON
  }
}

/** FFmpeg ships one native library per system. Each installer carries only the one for the computer that builds it. */
val nativePlatform = run {
  val os = System.getProperty("os.name").lowercase()
  val arm = System.getProperty("os.arch") in setOf("aarch64", "arm64")
  when {
    os.startsWith("mac") -> if (arm) "macosx-arm64" else "macosx-x86_64"
    os.startsWith("windows") -> "windows-x86_64"
    else -> if (arm) "linux-arm64" else "linux-x86_64"
  }
}

dependencies {
  implementation(project(":shared"))
  implementation(libs.compose.desktop)
  implementation(libs.jna)
  implementation(libs.nucleus.application)
  implementation(libs.nucleus.launcher.macos)
  implementation(libs.nucleus.launcher.windows)
  implementation(libs.nucleus.menu.macos)
  implementation(libs.nucleus.tray.app)
  runtimeOnly("${libs.javacpp.get()}:$nativePlatform")
  runtimeOnly("${libs.ffmpeg.get()}:$nativePlatform")
}

compose.desktop {
  application {
    mainClass = "com.programmersbox.clickwheel.desktop.MainKt"
    nativeDistributions {
      targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
      packageName = "Clickwheel"
      packageVersion = "1.0.0"
      modules("java.desktop", "jdk.unsupported")
      macOS {
        bundleID = "com.programmersbox.clickwheel"
        iconFile = file("icons/clickwheel.icns")
        // Now Playing and the media keys treat the app as a music player.
        appCategory = "public.app-category.music"
        // macOS asks before an app may look in these places, and shows the reason.
        infoPlist {
          extraKeysRawXml = listOf("DesktopFolder", "DocumentsFolder", "DownloadsFolder", "RemovableVolumes", "NetworkVolumes")
            .joinToString("") { "<key>NS${it}UsageDescription</key><string>Clickwheel looks here for music to play.</string>" }
        }
      }
      windows {
        iconFile = file("icons/clickwheel.ico")
        menu = true
        shortcut = true
        // Lets a newer installer replace an older version. Never change it.
        upgradeUuid = "8d0fe778-80c0-448b-bdf6-e86dd42ac6dc"
      }
      linux { iconFile = file("icons/clickwheel.png") }
    }
  }
}
