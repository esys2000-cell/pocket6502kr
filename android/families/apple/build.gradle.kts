plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.compose)
    alias(libs.plugins.pocket.android.native)
    alias(libs.plugins.kotlin.serialization)
}

// The emulators' sources, put in the repository root by tools/fetch-engines.sh.
val repositoryRoot: File = rootDir.parentFile
val appleWinSource: File = repositoryRoot.resolve("AppleWin-audetto")
val kegsSource: File = repositoryRoot.resolve("KEGS/src")

android {
    namespace = "com.pocket6502.apple"
    // The native code finds :shared:sound's library (sound::pocketsound).
    buildFeatures.prefab = true

    defaultConfig {
        externalNativeBuild {
            cmake {
                arguments += listOf(
                    "-DENABLE_NETWORKING=OFF",
                    "-DAPPLEWIN_SRC=${appleWinSource.absolutePath}",
                    "-DKEGS_SRC=${kegsSource.absolutePath}"
                )
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }

    // The app's ROM packaging reaches the native build: an app's external or
    // bundled variant uses the one here of the same name.
    flavorDimensions += "romPackaging"
    productFlavors {
        create("external") {
            dimension = "romPackaging"
            externalNativeBuild {
                cmake {
                    arguments += "-DPOCKET6502_BUNDLE_ROMS=OFF"
                }
            }
        }
        create("bundled") {
            dimension = "romPackaging"
            externalNativeBuild {
                cmake {
                    arguments += "-DPOCKET6502_BUNDLE_ROMS=ON"
                }
            }
        }
    }
}

dependencies {
    api(project(":shared:core"))
    api(project(":shared:design"))
    api(project(":shared:family"))
    api(project(":shared:library"))
    api(project(":shared:media"))
    api(project(":shared:roms"))
    api(project(":shared:words"))
    // The phone's sound stream, for the native code (prefab: sound::pocketsound).
    implementation(project(":shared:sound"))
    implementation(project(":shared:saves"))
    testImplementation(libs.junit)
    testImplementation(project(":shared:input"))
    // With its sample profiles, which the tests read as resources.
    testImplementation(testFixtures(project(":shared:controls")))
    testImplementation(testFixtures(project(":shared:core")))
    testImplementation(testFixtures(project(":shared:library")))
    testImplementation(testFixtures(project(":shared:media")))
    testImplementation(testFixtures(project(":shared:saves")))
}

// Tests read these from disk: NativeBindingTest the JNI functions in the
// C sources, the word list, profile and catalogue tests the assets. They're
// the tests' inputs, so a change to any of them runs the tests again.
tasks.withType<Test>().configureEach {
    inputs.dir("src/main/cpp")
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("nativeSources")
    inputs.dir("src/main/assets")
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("assets")
}
