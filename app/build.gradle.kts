plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

import java.util.Properties

/**
 * Release signing. Looked up, in order: keystore.properties in the project root,
 * ~/lived-signing/keystore.properties, then environment variables (used by CI).
 * With none of them, release builds fall back to the debug key so they still install.
 */
val signingProps: Properties? = listOf(
    rootProject.file("keystore.properties"),
    File(System.getProperty("user.home"), "lived-signing/keystore.properties"),
).firstOrNull { it.exists() }?.let { f -> Properties().apply { f.inputStream().use(::load) } }
    ?: System.getenv("LIVED_STORE_FILE")?.let { path ->
        Properties().apply {
            setProperty("storeFile", path)
            setProperty("storePassword", System.getenv("LIVED_STORE_PASSWORD"))
            setProperty("keyAlias", System.getenv("LIVED_KEY_ALIAS"))
            setProperty("keyPassword", System.getenv("LIVED_KEY_PASSWORD"))
        }
    }


android {
    namespace = "app.lived"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "app.lived"
        minSdk = 33 // Android 13 and above
        targetSdk = 37
        versionCode = 6
        versionName = "0.5.0"
        // Pixels are 64-bit only; x86_64 keeps the emulator working. Drops MapLibre's 32-bit native libs.
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
    }

    signingConfigs {
        if (signingProps != null) {
            create("release") {
                storeFile = file(signingProps.getProperty("storeFile"))
                storePassword = signingProps.getProperty("storePassword")
                keyAlias = signingProps.getProperty("keyAlias")
                keyPassword = signingProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.profileinstaller)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)
    implementation(libs.maplibre)

    testImplementation(libs.junit)
}
