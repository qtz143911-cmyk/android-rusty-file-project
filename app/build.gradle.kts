plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.rustyfiles.android"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.rustyfiles.android"
        minSdk = 24
        targetSdk = 37
        versionCode = 112
        versionName = "Ver 11.2"
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    sourceSets {
        getByName("main") {
            // Place compiled librf_android_ffi.so inside app/src/main/jniLibs/arm64-v8a/
            jniLibs.srcDirs("src/main/jniLibs")
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // JNA runtime required by UniFFI-generated Kotlin bindings (rf_android_ffi.kt)
    implementation("net.java.dev.jna:jna:5.17.0@aar")

    // Maintained FFmpegKit for Android (16KB page-size aligned, MediaCodec + x264/x265 + full codecs)
    val localFfmpegAar = file("libs/ffmpeg-kit-full-gpl-6.0.4.aar")
    if (localFfmpegAar.exists()) {
        implementation(files(localFfmpegAar))
    } else {
        implementation("dev.ffmpegkit-maintained:ffmpeg-kit-full-gpl:6.0.4")
    }

    testImplementation("junit:junit:4.13.2")
}
