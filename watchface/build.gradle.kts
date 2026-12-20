plugins {
    alias(libs.plugins.android.application)
}

val releaseVersionName = providers.gradleProperty("VERSION_NAME").orElse("1.0.0").get()
val versionCodeBase = providers.gradleProperty("VERSION_CODE_BASE").map { it.toInt() }.orElse(100009).get()
val signingKeystorePath = System.getenv("WATCHFACE_SIGNING_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
    ?: System.getenv("SIGNING_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
val hasReleaseSigning = signingKeystorePath != null && file(signingKeystorePath).exists()

android {
    enableKotlin = false
    namespace = "com.sa2s.prayertimes.watchface"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.sa2s.prayertimes.watchface"
        minSdk = 34
        targetSdk = 37
        // Distinct suffix (3) matching release versioning scheme
        versionCode = versionCodeBase * 10 + 3
        versionName = releaseVersionName
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(signingKeystorePath!!)
                storePassword = System.getenv("WATCHFACE_SIGNING_STORE_PASSWORD")?.takeIf { it.isNotBlank() }
                    ?: System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = System.getenv("WATCHFACE_SIGNING_KEY_ALIAS")?.takeIf { it.isNotBlank() }
                    ?: System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("WATCHFACE_SIGNING_KEY_PASSWORD")?.takeIf { it.isNotBlank() }
                    ?: System.getenv("SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = true
            isShrinkResources = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = false
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }
}
