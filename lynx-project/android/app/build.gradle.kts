plugins {
  id("com.android.application")
}

android {
  namespace = "com.nativemodule"
  compileSdk = 37

  defaultConfig {
    applicationId = "com.nativemodule.lynx"
    minSdk = 24
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  sourceSets {
    getByName("main") {
      // `bun run build` in lynx-project emits main.lynx.bundle into ../dist.
      assets.directories.add("../../dist")
    }
  }
}

kotlin {
  jvmToolchain(17)
}

dependencies {
  implementation("androidx.activity:activity-ktx:1.13.0")

  implementation("org.lynxsdk.lynx:lynx:4.3.0")
  implementation("org.lynxsdk.lynx:lynx-jssdk:4.3.0")
  implementation("org.lynxsdk.lynx:lynx-trace:4.3.0")
  implementation("org.lynxsdk.lynx:primjs:4.3.0")

  implementation("org.lynxsdk.lynx:lynx-service-log:4.3.0")
  implementation("org.lynxsdk.lynx:lynx-service-http:4.3.0")
  implementation("org.lynxsdk.lynx:lynx-service-image:4.3.0")
  implementation("com.squareup.okhttp3:okhttp:4.9.0")
  implementation("com.facebook.fresco:fresco:2.3.0")
  implementation("com.facebook.fresco:animated-gif:2.3.0")
  implementation("com.facebook.fresco:animated-webp:2.3.0")
  implementation("com.facebook.fresco:webpsupport:2.3.0")
  implementation("com.facebook.fresco:animated-base:2.3.0")
}
