import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

// Optional fixed release keystore loaded from keystore.properties (ignored by git)
// or CI environment variables (TAYF_KEYSTORE_PATH / PASSWORD / ALIAS / KEY_PASSWORD).
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun signingProp(propKey: String, envKey: String): String? =
    keystoreProps.getProperty(propKey)?.takeIf { it.isNotBlank() }
        ?: System.getenv(envKey)?.takeIf { it.isNotBlank() }

// Bundle the curated static feed (data/wallpapers.json) as an offline first-run fallback.
val feedAssetsDir = layout.buildDirectory.dir("generated/feedAssets")
val copyFeedAsset by tasks.registering(Copy::class) {
    from(rootProject.file("data/wallpapers.json"))
    into(feedAssetsDir)
}

android {
    namespace = "app.tayf.wallpapers"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.tayf.wallpapers"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        buildConfigField(
            "String",
            "FEED_URL",
            "\"https://raw.githubusercontent.com/mohmedklefa03-cmd/tayf-wallpapers/main/data/wallpapers.json\""
        )
        buildConfigField(
            "String",
            "FEED_MIRROR_URL",
            "\"https://cdn.jsdelivr.net/gh/mohmedklefa03-cmd/tayf-wallpapers@main/data/wallpapers.json\""
        )

        // Universal APK supporting BOTH 64-bit (arm64-v8a) and 32-bit (armeabi-v7a) devices
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    // Single universal APK (no ABI splits)
    splits {
        abi {
            isEnable = false
        }
    }

    sourceSets {
        getByName("main").assets.srcDir(feedAssetsDir)
    }

    signingConfigs {
        val ksPath = signingProp("storeFile", "TAYF_KEYSTORE_PATH")
        if (ksPath != null && file(ksPath).exists()) {
            create("release") {
                storeFile = file(ksPath)
                storePassword = signingProp("storePassword", "TAYF_KEYSTORE_PASSWORD")
                keyAlias = signingProp("keyAlias", "TAYF_KEY_ALIAS")
                keyPassword = signingProp("keyPassword", "TAYF_KEY_PASSWORD")
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
                ?: signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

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
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

tasks.named("preBuild") { dependsOn(copyFeedAsset) }

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    // Image loading with memory + disk cache (thumbnail -> full-res progressive loading)
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // Static JSON feed parsing
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // Room (favorites)
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // DataStore, WorkManager & Coroutines
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
