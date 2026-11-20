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

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }
}

dependencies {
    api(project(":shared:core"))
    // Zipped disks for cores that open no zips (ZippedDisks).
    implementation(project(":shared:media"))
    testFixturesApi(project(":shared:core"))
    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":shared:core")))
    // The phone check (src/androidTest): the fake core, in the test APK only.
    androidTestImplementation(project(":shared:libretro-fakecore"))
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
