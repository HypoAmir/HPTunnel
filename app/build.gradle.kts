plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.hptunnel.vpn"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.hptunnel.vpn"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "0.2.1"
        ndk { abiFilters += listOf("arm64-v8a") }
        externalNativeBuild {
            cmake {
                cppFlags += listOf("-std=c++20")
                arguments += listOf("-DANDROID_STL=c++_shared", "-DCMAKE_FIND_ROOT_PATH_MODE_PACKAGE=BOTH")
                System.getenv("OPENVPN3_ANDROID_DEPS")?.takeIf { it.isNotBlank() }?.let {
                    arguments += listOf(
                    "-DCMAKE_PREFIX_PATH=$it",
                    "-DASIO_INCLUDE_DIR=$it/include"
                )
                }
            }
        }
    }

    buildFeatures {\n        compose = true\n        aidl = true\n    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
    kotlinOptions { jvmTarget = "17" }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
    }

    packaging {
        jniLibs {
            // Both upstream WireGuard and AmneziaWG package libwg-go.so.
            // Keep a single copy so the APK can be merged.
            pickFirsts += "**/libwg-go.so"
            // The upstream and AmneziaWG tunnel artifacts also both ship libwg-quick.so.
            pickFirsts += "**/libwg-quick.so"
            // The standard WireGuard AAR and AmneziaWG source both include libwg.so.
            pickFirsts += "**/libwg.so"
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

// Only pin artifacts that break compileSdk 35 / restricted networks
configurations.configureEach {
    resolutionStrategy {
        force(
            "androidx.startup:startup-runtime:1.1.1",
            "androidx.core:core:1.15.0",
            "androidx.core:core-ktx:1.15.0"
        )
    }
}

dependencies {
    // Stable BOM that stays friendly with compileSdk 35
    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.navigation:navigation-compose:2.8.2")
    implementation("androidx.startup:startup-runtime:1.1.1")

    implementation("androidx.compose.ui:ui")
    // Backdrop blur for real Frosted Glass surfaces (kept scoped to Dark Glass UI).
    implementation("dev.chrisbanes.haze:haze:1.6.10")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")

    // Xray-core Android binding (built from the pinned official libXray source in CI).
    implementation(files("libs/libxray.aar"))

    // Standard WireGuard userspace tunnel
    implementation("com.wireguard.android:tunnel:1.0.20250531")
    // Full AmneziaWG embeddable tunnel
    implementation(project(":awg-tunnel"))

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")
    implementation("androidx.compose.animation:animation-core")

    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}