plugins {
  alias(libs.plugins.android.test)
  alias(libs.plugins.androidx.baselineprofile)
}

android {
  namespace = "com.programmersbox.clickwheel.benchmark"
  compileSdk { version = release(37) { minorApiLevel = 2 } }
  defaultConfig {
    // Benchmarks need Android 9, the app itself only 8.
    minSdk = 28
    targetSdk = 37
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }
  targetProjectPath = ":app"
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
}

kotlin {
  jvmToolchain(17)
}

baselineProfile {
  useConnectedDevices = true
}

dependencies {
  implementation(libs.androidx.benchmark.macro)
  implementation(libs.androidx.test.junit)
  implementation(libs.androidx.test.uiautomator)
}

androidComponents {
  onVariants { variant ->
    val loader = variant.artifacts.getBuiltArtifactsLoader()
    variant.instrumentationRunnerArguments.put("targetAppId", variant.testedApks.map { loader.load(it)!!.applicationId })
  }
}
