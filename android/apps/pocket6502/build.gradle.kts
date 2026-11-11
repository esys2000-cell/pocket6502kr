plugins {
    alias(libs.plugins.pocket.android.app)
}

android {
    namespace = "com.pocket6502"

    defaultConfig {
        applicationId = "com.pocket6502"
        versionCode = 29
        versionName = "0.9.1"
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
    // The app's screens, and the families they run.
    implementation(project(":shared:ui"))
    implementation(project(":families:apple"))
    implementation(project(":families:commodore"))
    // Its online library: only the asimov flavour has it.
    "asimovImplementation"(project(":families:apple-asimov"))
    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":shared:core")))
    // On-device smoke tests (src/androidTest): test APK only, not in the app.
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core.ktx)
    androidTestImplementation(libs.androidx.test.ext.junit)
    // The help screenshot tour (tools/screenshots.bat) taps the app's buttons by their text.
    androidTestImplementation(libs.androidx.test.uiautomator)
}

// NoMachineNamesTest reads the shared modules' sources from disk: they're
// its inputs, so a change to any of them runs it again.
tasks.withType<Test>().configureEach {
    inputs.files(fileTree(rootDir.resolve("shared")) { include("*/src/**") })
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("sharedSources")
}
