plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.native)
}

android {
    namespace = "com.rainbowdev.pocket.libretro"

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }
}

dependencies {
    api(project(":shared:core"))
}
