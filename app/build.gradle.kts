plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Debian rootfs published by .github/workflows/build-rootfs.yml.
// Its SHA-256 is pinned into the APK at build time (-Phos.rootfsSha256=...).
val rootfsVersion = rootProject.file("rootfs/VERSION").readText().trim()
val rootfsUrl = "https://github.com/stayerkw/TermuxUI/releases/download/" +
    "rootfs-v$rootfsVersion/hamedos-rootfs-arm64.tar.gz"
val rootfsSha256 = (project.findProperty("hos.rootfsSha256") as String?)?.trim().orEmpty()

android {
    namespace = "com.hamed.hamedos"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.hamed.hamedos"
        minSdk = 26
        // Like Termux: a Linux environment app targets API 28 so the Linux
        // programs it runs keep the classic exec/network behaviour that newer
        // target levels remove. Sideloaded only (not for Google Play).
        targetSdk = 28
        // CI passes -Phos.versionCode=<run number> so every build can update the
        // previous one from inside the app (Settings → App update).
        versionCode = (project.findProperty("hos.versionCode") as String?)?.toIntOrNull() ?: 5
        versionName = "0.3.0"

        // Phones only: the S25 Ultra and other 64-bit ARM devices.
        ndk { abiFilters += "arm64-v8a" }

        buildConfigField("String", "ROOTFS_VERSION", "\"$rootfsVersion\"")
        buildConfigField("String", "ROOTFS_URL", "\"$rootfsUrl\"")
        buildConfigField("String", "ROOTFS_SHA256", "\"$rootfsSha256\"")
        buildConfigField(
            "String", "UPDATE_URL",
            "\"https://github.com/stayerkw/TermuxUI/releases/download/hamedos-latest/\"",
        )
    }

    // proot, its loader and libtalloc ship as native files and must be
    // extracted to disk so they can be executed.
    packaging {
        jniLibs { useLegacyPackaging = true }
    }

    // HamedOS's own Linux scripts (rootfs/app-assets/overlay) also ship inside the
    // APK and are refreshed in Debian on every start, so script fixes reach the
    // phone with an app update — no need to download Debian again.
    sourceSets["main"].assets.srcDir(rootProject.file("rootfs/app-assets"))

    lint {
        disable += "ExpiredTargetSdkVersion"
        disable += "OldTargetApi"
    }

    // Fixed debug key (committed on purpose, debug only) so every CI build has
    // the same signature and can update the previous install on the phone.
    // A private release key must NEVER be committed.
    signingConfigs {
        getByName("debug") {
            storeFile = file("hamedos-debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = false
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
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // Only what the launcher needs: Activity + Compose (Material 3).
    val composeBom = platform("androidx.compose:compose-bom:2025.06.01")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core:1.16.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    // Unit tests for the runtime layer (no device needed).
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}
