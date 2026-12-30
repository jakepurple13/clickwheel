import java.util.Properties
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

val appVersion = providers.gradleProperty("appVersion").get()

dependencies {
  implementation(project(":shared"))
  implementation(libs.compose.desktop)
  implementation(libs.jna)
  implementation(libs.nucleus.application)
  implementation(libs.nucleus.launcher.macos)
  implementation(libs.nucleus.launcher.windows)
  implementation(libs.nucleus.menu.macos)
  implementation(libs.nucleus.tray.app)
  implementation(libs.nucleus.updater)
  testImplementation(kotlin("test"))
  runtimeOnly("${libs.javacpp.get()}:$nativePlatform")
  runtimeOnly("${libs.ffmpeg.get()}:$nativePlatform")
}

val onWindows = System.getProperty("os.name").startsWith("Windows")
val appResources = layout.buildDirectory.dir("appResources")

/** Compiles a program from src/windowsHelper. Only Windows can build these, and only Windows needs them. */
fun windowsProgram(task: String, name: String, folder: Provider<Directory>) = tasks.register<Exec>(task) {
  val sources = layout.projectDirectory.dir("src/windowsHelper")
  inputs.dir(sources)
  outputs.dir(folder)
  commandLine("cmd", "/c", sources.file("build.bat").asFile.path, sources.file("$name.cpp").asFile.path, folder.get().asFile.path)
}

/** What lets the Windows app see and control the songs of other apps. */
val windowsHelper = windowsProgram("windowsHelper", "now-playing", appResources.map { it.dir("windows") })
val testPlayer = windowsProgram("windowsTestPlayer", "test-player", layout.buildDirectory.dir("windowsTestPlayer"))

if (onWindows) {
  tasks.matching { it.name == "prepareAppResources" }.configureEach { dependsOn(windowsHelper) }
  tasks.test {
    dependsOn(windowsHelper, testPlayer)
    systemProperty("compose.application.resources.dir", appResources.get().dir("windows").asFile.path)
    systemProperty("testPlayer", layout.buildDirectory.file("windowsTestPlayer/test-player.exe").get().asFile.path)
    testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
  }
}

compose.desktop {
  application {
    mainClass = "com.programmersbox.clickwheel.desktop.MainKt"
    // Otherwise the installers carry the Java that runs Gradle, which may be too old for the app.
    javaHome = javaToolchains.launcherFor(java.toolchain).get().metadata.installationPath.asFile.path
    jvmArgs("-Dclickwheel.version=$appVersion")
    // Other builds do not look for updates, because a release would replace what is being worked on.
    if (hasProperty("release")) {
      // "test" also lets NUCLEUS_UPDATER_FEED_URL name another place to update from.
      jvmArgs("-Dclickwheel.updates=" + if (hasProperty("testUpdates")) "test" else "on")
    }
    nativeDistributions {
      targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
      packageName = "Clickwheel"
      packageVersion = appVersion
      if (onWindows) appResourcesRootDir = appResources
      // The last two are for the updater: GitHub needs the ciphers of jdk.crypto.ec.
      modules("java.desktop", "jdk.unsupported", "java.net.http", "jdk.crypto.ec")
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
        // Installing an update then needs no administrator.
        perUserInstall = true
        // Lets a newer installer replace an older version. Never change it.
        upgradeUuid = "8d0fe778-80c0-448b-bdf6-e86dd42ac6dc"
      }
      linux { iconFile = file("icons/clickwheel.png") }
    }
  }
}

// The same certificate on every build lets macOS remember which folders the app may read.
if (System.getProperty("os.name").startsWith("Mac")) {
  val key = System.getenv("CLICKWHEEL_MAC_KEY")?.let(::File) ?: File(System.getProperty("user.home"), ".android/clickwheel-mac.p12")
  val script = file("sign-mac.sh")
  val output = layout.buildDirectory.dir("compose/binaries/main").get().asFile
  val app = output.resolve("app/Clickwheel.app")
  // The first task makes the app and signs it with the key. The second packs it, and gets the signed app.
  val signed = mapOf("createDistributableImpl" to key, "packageDmg" to output.resolve("dmg/Clickwheel-$appVersion.dmg"))
  if (key.isFile) tasks.matching { it.name in signed }.configureEach {
    val keyOrDmg = signed.getValue(name)
    inputs.files(script, key)
    doLast {
      val password = System.getenv("CLICKWHEEL_MAC_KEY_PASSWORD") ?: Properties().run {
        key.resolveSibling("clickwheel-mac.properties").inputStream().use(::load)
        getProperty("password")
      }
      val signing = ProcessBuilder(script.path, app.path, keyOrDmg.path).redirectErrorStream(true)
        .apply { environment()["MAC_KEY_PASSWORD"] = password }.start()
      val messages = signing.inputStream.bufferedReader().readText()
      check(signing.waitFor() == 0) { "Could not sign the Mac app: $messages" }
    }
  }
}
