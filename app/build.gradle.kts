import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.takahirom.roborazzi")
}

android {
    namespace = "app.twinpic"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.twinpic"
        minSdk = 30
        targetSdk = 36
        // CI passes a growing number for store uploads; local builds use 1.
        versionCode = (System.getenv("TWINPIC_VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("TWINPIC_VERSION_NAME") ?: "0.1.0"

        // Modern phones only; keeps the APK small (ML Kit ships large native libraries).
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    // Upload key from environment variables (never committed). Without them the debug key is used,
    // so local release builds stay installable.
    val keystore = System.getenv("TWINPIC_KEYSTORE")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (keystore != null) {
            create("upload") {
                storeFile = keystore
                storePassword = System.getenv("TWINPIC_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("TWINPIC_KEY_ALIAS")
                keyPassword = System.getenv("TWINPIC_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        // Installs next to the normal app as "Twinpic Debug" with a grey icon.
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            // R8 shrinks, optimizes and obfuscates the code (Google Play expects this). The mapping
            // file travels inside the app bundle, so Play Console shows readable crash reports.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("upload") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("com.google.mlkit:face-detection:16.1.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")

    // Screenshot tests (README images), rendered on the JVM without a device.
    testImplementation(composeBom)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.test.ext:junit-ktx:1.2.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.40.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.40.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
