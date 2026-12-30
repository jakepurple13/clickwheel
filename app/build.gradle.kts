plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.androidx.baselineprofile)
}

android {
  namespace = "com.programmersbox.clickwheel"
  compileSdk { version = release(37) { minorApiLevel = 2 } }
  defaultConfig {
    applicationId = "com.programmersbox.clickwheel"
    minSdk = 26
    targetSdk = 37
    versionCode = 1
    versionName = "1.0"
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
      // Debug key so the release build can be installed. Replace it before publishing.
      signingConfig = signingConfigs.getByName("debug")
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
