plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val releaseVersionName = providers.gradleProperty("VERSION_NAME").orElse("1.0.0").get()
val versionCodeBase = providers.gradleProperty("VERSION_CODE_BASE").map { it.toInt() }.orElse(100009).get()
val signingKeystorePath = System.getenv("SIGNING_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
val hasReleaseSigning = signingKeystorePath != null && file(signingKeystorePath).exists()

android {
    namespace = "com.prayertimes.wear"
    compileSdk = 37

    defaultConfig {
        // Shared with :mobile so Wearable Data Layer sync works seamlessly
        applicationId = "com.sa2s.prayertimes"
        minSdk = 33
        targetSdk = 36
        // Distinct suffix (2) so :mobile and :wear never collide on Google Play
        versionCode = versionCodeBase * 10 + 2
        versionName = releaseVersionName
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(signingKeystorePath!!)
                storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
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
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":core"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.fragment)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    // Wear OS Compose
    implementation(libs.androidx.wear.compose.foundation)
    implementation(libs.androidx.wear.compose.material3)
    debugImplementation(libs.androidx.wear.compose.ui.tooling)

    // Complications & Tiles
    implementation(libs.androidx.wear.complications.ktx)
    implementation(libs.androidx.wear.tiles)
    implementation(libs.androidx.wear.protolayout)
    implementation(libs.androidx.wear.protolayout.material)
    implementation(libs.androidx.concurrent.futures.ktx)
    implementation(libs.guava.android)

    // Wearable Data Layer
    implementation(libs.play.services.wearable)
}
