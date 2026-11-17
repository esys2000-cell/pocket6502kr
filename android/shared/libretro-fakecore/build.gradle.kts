plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.native)
}

// The libretro host's pretend core (shared/libretro/src/test/native), built
// for the phone so :shared:libretro's phone check can run a game in a real
// engine process. Only that check's test APK depends on it: no app does.
android {
    namespace = "com.rainbowdev.pocket.libretro.fakecore"

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }
}
