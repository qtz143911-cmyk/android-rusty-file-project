plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.rustyfiles.android"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.alokdev.asfileexplorer"
        minSdk = 24
        targetSdk = 37
        versionCode = 112
        versionName = "Ver 11.2"
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    signingConfigs {
        create("release") {
            val keystorePath = System.getenv("KEYSTORE_FILE")
            val keystorePass = System.getenv("KEYSTORE_PASSWORD")
            val alias = System.getenv("KEY_ALIAS")
            val keyPass = System.getenv("KEY_PASSWORD")
            if (!keystorePath.isNullOrBlank() && file(keystorePath).exists() &&
                !keystorePass.isNullOrBlank() && !alias.isNullOrBlank() && !keyPass.isNullOrBlank()
            ) {
                storeFile = file(keystorePath)
                storePassword = keystorePass
                keyAlias = alias
                keyPassword = keyPass
            }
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
            val releaseConfig = signingConfigs.getByName("release")
            signingConfig = if (releaseConfig.storeFile != null) releaseConfig else signingConfigs.getByName("debug")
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

    // CipherBeam v2.2 native E2EE multi-lane transfer module (replaces Ferry)
    implementation(project(":cipherbeam"))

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
