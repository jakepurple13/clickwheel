import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.androidx.baselineprofile)
}

/** The key that signs releases stays outside the project. GitHub passes it in, and a computer keeps it in ~/.android. */
val keyFolder = File(System.getProperty("user.home"), ".android")
val keyFile = providers.environmentVariable("CLICKWHEEL_KEYSTORE").map(::File).getOrElse(keyFolder.resolve("clickwheel.keystore"))
val signingPassword = providers.environmentVariable("CLICKWHEEL_KEYSTORE_PASSWORD")
  .orElse(
    providers.fileContents(layout.projectDirectory.file(keyFolder.resolve("clickwheel.properties").path)).asText
      .map { text -> Properties().apply { load(text.reader()) }.getProperty("storePassword") },
  )
  .orNull

val appVersion = providers.gradleProperty("appVersion").get()

android {
  namespace = "com.programmersbox.clickwheel"
  compileSdk { version = release(37) { minorApiLevel = 2 } }
  defaultConfig {
    applicationId = "com.programmersbox.clickwheel"
    minSdk = 26
    targetSdk = 37
    // 1.2.3 becomes 10203. Android only updates to a higher number.
    versionCode = appVersion.split(".").fold(0) { code, part -> code * 100 + part.toInt() }
    versionName = appVersion
  }

  signingConfigs {
    if (signingPassword != null && keyFile.isFile) create("release") {
      storeFile = keyFile
      storePassword = signingPassword
      keyAlias = "clickwheel"
      keyPassword = signingPassword
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
      // Without the key anyone can still build and install the app, but not update a real release.
      signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    aidl = false
    buildConfig = false
    shaders = false
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  jvmToolchain(17)
}

// Profiling builds install beside the real app, so they never touch its settings.
androidComponents {
  listOf("benchmarkRelease", "nonMinifiedRelease").forEach { type ->
    onVariants(selector().withBuildType(type)) { it.applicationId = "com.programmersbox.clickwheel.benchmark.target" }
  }
}

dependencies {
  implementation(project(":shared"))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.profileinstaller)
  baselineProfile(project(":benchmark"))
}
