plugins {
    alias(libs.plugins.pocket.android.app)
    alias(libs.plugins.pocket.android.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.pocket6502"

    defaultConfig {
        applicationId = "com.pocket6502"
        versionCode = 28
        versionName = "0.9.0"
    }

    flavorDimensions += listOf("romPackaging", "onlineLibrary")
    productFlavors {
        create("external") {
            dimension = "romPackaging"
            buildConfigField("boolean", "BUNDLED_ROMS", "false")
        }
        create("bundled") {
            dimension = "romPackaging"
            applicationIdSuffix = ".bundled"
            versionNameSuffix = "-bundled"
            buildConfigField("boolean", "BUNDLED_ROMS", "true")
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

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    // The Apple family, and through it every shared module.
    implementation(project(":families:apple"))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.foundation)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.core.ktx)
    implementation(libs.documentfile)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":shared:core")))
    testImplementation(libs.json)
    // On-device smoke tests (src/androidTest): test APK only, not in the app.
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core.ktx)
    androidTestImplementation(libs.androidx.test.ext.junit)
    // The help screenshot tour (tools/screenshots.bat) taps the app's buttons by their text.
    androidTestImplementation(libs.androidx.test.uiautomator)
}
