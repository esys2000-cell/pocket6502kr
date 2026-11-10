plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.native)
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
    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":shared:core")))
}
