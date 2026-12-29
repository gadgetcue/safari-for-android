plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.ios.safari"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "com.safari.browser"
        minSdk = 26
        targetSdk = 35
        versionCode = 125
        versionName = "0.20.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    // "github" is the sideloaded Safari; "play" is Modern Browser, without what Google Play forbids
    flavorDimensions += "store"
    productFlavors {
        create("github") {
            dimension = "store"
            isDefault = true
            buildConfigField("boolean", "PLAY", "false")
            buildConfigField("String", "APP_NAME", "\"Safari\"")
        }
        create("play") {
            dimension = "store"
            applicationId = "com.gadgetcue.modernbrowser"
            targetSdk = 36
            buildConfigField("boolean", "PLAY", "true")
            buildConfigField("String", "APP_NAME", "\"Modern Browser\"")
        }
    }

    signingConfigs {
        create("release") {
            storeFile = file(System.getenv("SAFARI_KEYSTORE") ?: "safari-release.jks")
            storePassword = System.getenv("SAFARI_KEYSTORE_PASS") ?: "safari2026"
            keyAlias = System.getenv("SAFARI_KEY_ALIAS") ?: "safari"
            keyPassword = System.getenv("SAFARI_KEY_PASS") ?: "safari2026"
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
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
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        // Only Glasmio's liquid menu loads this, and the app does not use that menu
        jniLibs {
            // Compressed in the APK, which keeps the WireGuard engine for four processors small
            useLegacyPackaging = true
            // Only needed by WireGuard's root mode, which the app does not use
            excludes += "**/libwg.so"
            excludes += listOf("**/x86/libwg-go.so", "**/x86_64/libwg-go.so")
            excludes += "**/libwg-quick.so"
            excludes += "**/libglasmio_liquid_menu_sdf.so"
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

// Glasmio's icon pack is Apple's SF Symbols: it must never be packaged
configurations.all {
    exclude(group = "io.github.neoruaa.glasmio", module = "glasmio-icons")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.09.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.fragment:fragment-ktx:1.8.9")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("com.google.zxing:core:3.5.3")
    // Glasmio glass (Apache 2.0). Its icon pack holds Apple's SF Symbols, so it is left out.
    // glasmio-ui has its switch, slider, segmented control and menus
    implementation("io.github.neoruaa.glasmio:glasmio-ui:0.1.7")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    // The official WireGuard tunnel (Apache 2.0), for the VPN switch
    "githubImplementation"("com.wireguard.android:tunnel:1.0.20260102")

    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
