plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.native)
}

// The phone's sound output for every machine, as a native library only:
// libpocketsound.so and its header (sound_stream.h), published through
// prefab to the modules whose native code plays sound. Its tests are
// src/test/native/run-tests.sh.
android {
    namespace = "com.rainbowdev.pocket.sound"
    buildFeatures.prefabPublishing = true

    prefab {
        create("pocketsound") {
            headers = "src/main/cpp/include"
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }
}
