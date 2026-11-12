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
    implementation(project(":shared:saves"))
    testImplementation(libs.junit)
    testImplementation(project(":shared:input"))
    // With its sample profiles, which the tests read as resources.
    testImplementation(testFixtures(project(":shared:controls")))
    testImplementation(testFixtures(project(":shared:core")))
    testImplementation(testFixtures(project(":shared:media")))
    testImplementation(testFixtures(project(":shared:saves")))
}

// NativeBindingTest reads the JNI functions from the C sources on disk:
// they're its inputs, so renaming one runs it again.
tasks.withType<Test>().configureEach {
    inputs.dir("src/main/cpp")
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("nativeSources")
}
