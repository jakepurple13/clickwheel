plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.android.kmp.library)
  alias(libs.plugins.compose.multiplatform)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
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
