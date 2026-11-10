plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.native)
}

// vice-libretro, put in the repository root by tools/fetch-engines.sh.
val viceSource: File = rootDir.parentFile.resolve("vice-libretro")

android {
    namespace = "com.rainbowdev.pocket.commodore"

    defaultConfig {
        externalNativeBuild {
            ndkBuild {
                arguments += "VICE_SRC=${viceSource.absolutePath}"
            }
        }
    }

    // ndk-build, not CMake: the core's source lists are its Makefile.common.
    externalNativeBuild {
        ndkBuild {
            path = file("src/main/cpp/Android.mk")
        }
    }
}
