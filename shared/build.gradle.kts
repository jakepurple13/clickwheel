plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.android.kmp.library)
  alias(libs.plugins.compose.multiplatform)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

/** What lets the Mac app see and control the songs of other apps. Only a Mac can build it, and only a Mac needs it. */
val macHelper = tasks.register<Exec>("macHelper") {
  val source = layout.projectDirectory.file("src/macHelper/now-playing.m")
  val library = layout.buildDirectory.file("macHelper/now-playing.dylib")
  inputs.file(source)
  outputs.dir(layout.buildDirectory.dir("macHelper"))
  commandLine(
    "xcrun", "clang", "-dynamiclib", "-fobjc-arc", "-O2", "-Wall", "-mmacosx-version-min=11.0",
    // Perl itself runs as arm64e on Apple silicon.
    "-arch", "arm64e", "-arch", "arm64", "-arch", "x86_64",
    "-framework", "Foundation", "-framework", "CoreServices", "-framework", "CoreAudio", "-framework", "AudioToolbox",
    source.asFile.path, "-o", library.get().asFile.path,
  )
}

kotlin {
  jvmToolchain(17)

  android {
    namespace = "com.programmersbox.clickwheel.shared"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    minSdk = 26
    androidResources { enable = true }
    withHostTest {}
  }
  jvm()
  listOf(iosArm64(), iosSimulatorArm64()).forEach {
    it.binaries.framework {
      baseName = "Shared"
      isStatic = true
    }
  }

  sourceSets {
    commonMain.dependencies {
      api(libs.compose.runtime)
      api(libs.compose.ui)
      implementation(libs.compose.foundation)
      implementation(libs.compose.animation)
      api(libs.navigation3.ui)
      api(libs.lifecycle.viewmodel.compose)
      implementation(libs.lifecycle.runtime.compose)
      implementation(libs.datastore.preferences)
      implementation(libs.kotlinx.serialization.json)
      implementation(libs.kotlinx.coroutines.core)
    }
    commonTest.dependencies {
      implementation(kotlin("test"))
    }
    androidMain.dependencies {
      implementation(libs.androidx.core.ktx)
      implementation(libs.androidx.activity.compose)
      implementation(libs.datastore.preferences.android)
      implementation(libs.kotlinx.coroutines.guava)
      implementation(libs.media3.exoplayer)
      implementation(libs.media3.session)
    }
    if (System.getProperty("os.name").startsWith("Mac")) jvmMain { resources.srcDir(macHelper) }
    jvmMain.dependencies {
      implementation(libs.javacpp)
      implementation(libs.ffmpeg)
      implementation(libs.nucleus.media.control)
      implementation(libs.nucleus.fs.watcher)
      implementation(libs.nucleus.system.info)
      // JavaCV lists every camera and vision library it supports; only its FFmpeg part is used.
      implementation(libs.javacv.get().toString()) { isTransitive = false }
    }
  }
}
