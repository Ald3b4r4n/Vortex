plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val appVersion = rootProject.extra["appVersion"] as String
val versionParts = appVersion.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
val computedVersionCode = versionParts.getOrElse(0) { 1 } * 10000 +
        versionParts.getOrElse(1) { 0 } * 100 + versionParts.getOrElse(2) { 0 }

android {
    namespace = "app.vortex.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.vortex.android"
        minSdk = 26
        targetSdk = 35
        versionCode = computedVersionCode
        versionName = appVersion
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    signingConfigs {
        create("release") {
            val ksPath = System.getenv("VORTEX_KEYSTORE") ?: "vortex-release.jks"
            storeFile = file(ksPath)
            storePassword = System.getenv("VORTEX_KEYSTORE_PASSWORD") ?: "vortex-oss"
            keyAlias = System.getenv("VORTEX_KEY_ALIAS") ?: "vortex"
            keyPassword = System.getenv("VORTEX_KEY_PASSWORD") ?: "vortex-oss"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    sourceSets["main"].java.srcDir("../shared/src/main/kotlin")

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += setOf("META-INF/AL2.0", "META-INF/LGPL2.1", "META-INF/*.kotlin_module")
        }
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons.extended)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.coroutines.core)
    implementation(libs.coroutines.android)
    implementation(libs.libtorrent4j)
    implementation(libs.libtorrent4j.android.arm64)
    implementation(libs.libtorrent4j.android.arm)
    implementation(libs.libtorrent4j.android.x86_64)
}
