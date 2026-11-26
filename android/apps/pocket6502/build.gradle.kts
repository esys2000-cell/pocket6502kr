plugins {
    alias(libs.plugins.pocket.android.app)
}

android {
    namespace = "com.pocket6502"

    defaultConfig {
        applicationId = "com.pocket6502"
        versionCode = 36
        versionName = "0.12.1"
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
        }
        // The online libraries (Asimov's Apple II games, Atarimania's Atari games,
        // WHDownload's and Amiga 500 Archive's Amiga games):
        // the only flavour with network code.
        create("online") {
            dimension = "onlineLibrary"
            versionNameSuffix = "-online"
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
    implementation(project(":families:atari"))
    implementation(project(":families:amiga"))
    // What its own code builds on: its config, look and families' wiring.
    implementation(project(":shared:core"))
    implementation(project(":shared:design"))
    implementation(project(":shared:family"))
    implementation(project(":shared:library"))
    implementation(project(":shared:libretro"))
    // Its online libraries: only the online flavour has them.
    "onlineImplementation"(project(":families:apple-asimov"))
    "onlineImplementation"(project(":families:atari-online"))
    "onlineImplementation"(project(":families:amiga-online"))
    "onlineImplementation"(project(":shared:online"))
    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":shared:core")))
    // On-device smoke tests (src/androidTest): test APK only, not in the app.
    // They check the app's screens through the shared modules' own types.
    androidTestImplementation(project(":shared:controls"))
    androidTestImplementation(project(":shared:input"))
    androidTestImplementation(project(":shared:media"))
    androidTestImplementation(project(":shared:roms"))
    androidTestImplementation(project(":shared:saves"))
    androidTestImplementation(project(":shared:words"))
    // The upgrade check reads the ROM folder as the app does.
    androidTestImplementation(libs.documentfile)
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
