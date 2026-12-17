import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.ktlint)
}

// ktlint: style/format checks. `./gradlew ktlintCheck` to verify, `ktlintFormat`
// to auto-fix. Rules are tuned in the repo-root .editorconfig.
ktlint {
    version.set(libs.versions.ktlintTool.get())
    // Generated sources (e.g. Compose resources' Res.kt) are excluded via the
    // repo-root .editorconfig (`[**/build/**] ktlint = disabled`).
}

kotlin {
    // ----- Android target (produces the APK) -----
    androidTarget {
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }

    // ----- Desktop target (JVM) — reuses everything in commonMain -----
    jvm("desktop")

    sourceSets {
        val desktopMain by getting

        // Both targets run on the JVM, so plain-JVM helpers (the file-backed blob
        // storage behind AppStorage) are kept in one file and compiled into each,
        // rather than copied into androidMain and desktopMain by hand.
        val jvmSharedDir = "src/jvmShared/kotlin"
        androidMain.get().kotlin.srcDir(jvmSharedDir)
        desktopMain.kotlin.srcDir(jvmSharedDir)

        // commonMain = the code shared by Android AND desktop:
        // the Max protocol client, data models, repository, ViewModel and Compose UI.
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.components.resources)

            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.androidx.lifecycle.runtime.compose)

            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)

            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.websockets)

            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor3)
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }

        androidMain.dependencies {
            implementation(compose.preview)
            implementation(libs.androidx.activity.compose)
            implementation(libs.ktor.client.okhttp) // Ktor engine for Android
            implementation(libs.androidx.media3.exoplayer) // in-app video playback
            implementation(libs.androidx.media3.ui)
            // Some videos are only offered as HLS; without this module ExoPlayer's default
            // factory can't load HLS and throws ClassNotFoundException on play.
            implementation(libs.androidx.media3.exoplayer.hls)
            // QR scanning (web-login authorize)
            implementation(libs.androidx.camera.camera2)
            implementation(libs.androidx.camera.lifecycle)
            implementation(libs.androidx.camera.view)
            implementation(libs.mlkit.barcode.scanning)
            // Optional, user-initiated translation. Language models are downloaded on demand.
            implementation(libs.mlkit.translate)
            implementation(libs.mlkit.language.id)
            // WebRTC media stack for voice/video calls (standard Google WebRTC,
            // BSD-licensed — NOT VK's binaries). Native .so per ABI.
            implementation(libs.stream.webrtc.android)
        }

        val androidInstrumentedTest by getting {
            dependencies {
                implementation(libs.androidx.test.runner)
                implementation(libs.androidx.test.espresso.core)
                implementation(libs.androidx.compose.ui.test.junit4)
            }
        }

        desktopMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.kotlinx.coroutines.swing)
            implementation(libs.ktor.client.cio) // Ktor engine for desktop JVM
        }
    }
}

val maxYouVersion = "0.3.0"

android {
    namespace = "dev.g4ytt.maxyou"
    compileSdk =
        libs.versions.android.compileSdk
            .get()
            .toInt()

    defaultConfig {
        applicationId = "dev.g4ytt.maxyou"
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
        targetSdk =
            libs.versions.android.targetSdk
                .get()
                .toInt()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionCode = 4
        versionName = maxYouVersion
        manifestPlaceholders["appLabel"] = "@string/app_name"
    }

    // Signing a release is optional and uses a separate keystore.
    val storeFilePath = System.getenv("MAXYOU_KEYSTORE")
    if (storeFilePath != null) {
        signingConfigs {
            create("release") {
                storeFile = file(storeFilePath)
                storePassword = System.getenv("MAXYOU_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("MAXYOU_KEY_ALIAS")
                keyPassword = System.getenv("MAXYOU_KEY_PASSWORD")
            }
        }
    }

    // Preserve the signing identity of existing local builds. Fresh clones use
    // the Android plugin's automatically generated debug keystore.
    val previousKey = rootProject.file("../build/maxyou-debug.jks")
    if (previousKey.isFile) {
        signingConfigs.getByName("debug").storeFile = previousKey
    }

    buildTypes {
        getByName("debug") {
            isDebuggable = false
        }
        getByName("release") {
            // R8 code shrinking + obfuscation. Library consumer rules (Ktor, Coil,
            // kotlinx-serialization, coroutines) are applied automatically; our extra
            // keeps live in proguard-rules.pro.
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (storeFilePath != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    // Compress the per-ABI media and translation libraries in the universal APK.
    packaging.jniLibs.useLegacyPackaging = true

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

// Generate the resource accessors (Res.drawable.*) under a stable, explicit
// package so UI code imports `dev.g4ytt.maxyou.resources.Res` predictably.
compose.resources {
    publicResClass = true
    packageOfResClass = "dev.g4ytt.maxyou.resources"
}

compose.desktop {
    application {
        mainClass = "dev.g4ytt.maxyou.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "MaxYou"
            packageVersion = maxYouVersion
            // Apple requires a positive major version for both DMG identifiers.
            macOS {
                packageVersion = "1.0.0"
                packageBuildVersion = "1.0.0"
            }
        }
    }
}
