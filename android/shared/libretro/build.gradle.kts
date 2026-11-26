plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.native)
    alias(libs.plugins.pocket.libretro.pc.host)
    alias(libs.plugins.pocket.libretro.pc.tests)
}

android {
    namespace = "com.rainbowdev.pocket.libretro"
    testFixtures.enable = true
    buildFeatures.aidl = true
    // The native code finds :shared:sound's library (sound::pocketsound).
    buildFeatures.prefab = true

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }
}

dependencies {
    api(project(":shared:core"))
    // Packed disks, unpacked for the cores (PackedDisks).
    implementation(project(":shared:media"))
    // The phone's sound stream, for the native code (prefab: sound::pocketsound).
    implementation(project(":shared:sound"))
    testFixturesApi(project(":shared:core"))
    // TestCoreFolders makes a start's folders in a test's TemporaryFolder.
    testFixturesApi(libs.junit)
    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":shared:core")))
    // The phone check (src/androidTest): the fake core, in the test APK only.
    androidTestImplementation(project(":shared:libretro-fakecore"))
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
