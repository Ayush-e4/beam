plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ktlint)
}

android {
    namespace = "app.beam"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    // Same NDK as :core, so the packaged Rust and JNA libraries get stripped.
    ndkVersion = libs.versions.ndk.get()

    defaultConfig {
        applicationId = "app.beam"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"

        // Only the ABIs :core builds the engine for; JNA alone ships more, which would install
        // on devices where the engine is missing.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Where phones and browsers meet to pair. `-Pbeam.signalUrl=wss://…` sets it; debug
        // builds default to a local service on the Mac, reached through `adb reverse`.
        buildConfigField("String", "SIGNAL_URL", "\"${signalUrl("")}\"")
    }

    buildTypes {
        debug {
            buildConfigField("String", "SIGNAL_URL", "\"${signalUrl("ws://127.0.0.1:8787")}\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        warningsAsErrors = true
        abortOnError = true
        checkDependencies = true
    }
}

/** The signaling service from `-Pbeam.signalUrl`, else [fallback]. */
fun signalUrl(fallback: String): String =
    providers.gradleProperty("beam.signalUrl").orNull ?: fallback

/** The web's design tokens, which the Compose theme mirrors (checked by BeamColorsTest). */
val designTokens: File = rootProject.file("../packages/ui/src/tokens.ts")

tasks.withType<Test>().configureEach {
    inputs.file(designTokens).withPathSensitivity(PathSensitivity.NONE)
    systemProperty("beam.designTokens", designTokens.path)
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}

dependencies {
    implementation(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.compose)
    implementation(libs.zxing.cpp)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
}
