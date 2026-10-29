import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val keystoreProperties = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) load(f.inputStream())
}

android {
    namespace = "com.pocket6502"
    compileSdk = 36

    signingConfigs {
        create("release") {
            val f = rootProject.file(keystoreProperties["storeFile"] as? String ?: "")
            if (f.exists()) {
                storeFile = f
                storePassword = keystoreProperties["storePassword"] as? String
                keyAlias = keystoreProperties["keyAlias"] as? String
                keyPassword = keystoreProperties["keyPassword"] as? String
            }
        }
    }

    defaultConfig {
        applicationId = "com.pocket6502"
        minSdk = 26
        targetSdk = 36
        versionCode = 23
        versionName = "0.6.4"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += listOf("arm64-v8a")
        }

        externalNativeBuild {
            cmake {
                arguments += listOf(
                    "-DENABLE_NETWORKING=OFF",
                    "-DANDROID_STL=c++_shared"
                )
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    ndkVersion = "29.0.14206865"

    buildTypes {
        debug {
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    flavorDimensions += listOf("romPackaging", "onlineLibrary")
    productFlavors {
        create("external") {
            dimension = "romPackaging"
            buildConfigField("boolean", "BUNDLED_ROMS", "false")
            externalNativeBuild {
                cmake {
                    arguments += "-DPOCKET6502_BUNDLE_ROMS=OFF"
                }
            }
        }
        create("bundled") {
            dimension = "romPackaging"
            applicationIdSuffix = ".bundled"
            versionNameSuffix = "-bundled"
            buildConfigField("boolean", "BUNDLED_ROMS", "true")
            externalNativeBuild {
                cmake {
                    arguments += "-DPOCKET6502_BUNDLE_ROMS=ON"
                }
            }
        }
        create("offline") {
            dimension = "onlineLibrary"
            buildConfigField("boolean", "ASIMOV_ENABLED", "false")
        }
        create("asimov") {
            dimension = "onlineLibrary"
            versionNameSuffix = "-online"
            buildConfigField("boolean", "ASIMOV_ENABLED", "true")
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

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.8"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.01.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.8.2")
    // 2.8.x: LocalLifecycleOwner lives in lifecycle-runtime-compose. 2.8.2+
    // works with Compose 1.6 (this BOM); 2.11+ would need Compose 1.7.
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.documentfile:documentfile:1.0.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20260719")
    // On-device smoke tests (src/androidTest): test APK only, not in the app.
    androidTestImplementation("androidx.test:runner:1.5.2")
    androidTestImplementation("androidx.test:core-ktx:1.5.0")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    // The help screenshot tour (tools/screenshots.bat) taps the app's buttons by their text.
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
}
