plugins {
    alias(libs.plugins.pocket.android.app)
    alias(libs.plugins.pocket.android.compose)
    alias(libs.plugins.pocket.android.native)
    alias(libs.plugins.kotlin.serialization)
}

// The emulators' sources, put in the repository root by tools/fetch-engines.sh.
val repositoryRoot: File = rootDir.parentFile
val appleWinSource: File = repositoryRoot.resolve("AppleWin-audetto")
val kegsSource: File = repositoryRoot.resolve("KEGS/src")

android {
    namespace = "com.pocket6502"

    defaultConfig {
        applicationId = "com.pocket6502"
        versionCode = 28
        versionName = "0.9.0"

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

    flavorDimensions += listOf("romPackaging", "onlineLibrary")
    productFlavors {
        create("external") {
            dimension = "romPackaging"
            buildConfigField("boolean", "BUNDLED_ROMS", "false")
            externalNativeBuild {
                cmake {
                    arguments += "-DPOCKET6502_BUNDLE_ROMS=OFF"
                }
            }
        }
        create("bundled") {
            dimension = "romPackaging"
            applicationIdSuffix = ".bundled"
            versionNameSuffix = "-bundled"
            buildConfigField("boolean", "BUNDLED_ROMS", "true")
            externalNativeBuild {
                cmake {
                    arguments += "-DPOCKET6502_BUNDLE_ROMS=ON"
                }
            }
        }
        create("offline") {
            dimension = "onlineLibrary"
            buildConfigField("boolean", "ASIMOV_ENABLED", "false")
        }
        create("asimov") {
            dimension = "onlineLibrary"
            versionNameSuffix = "-online"
            buildConfigField("boolean", "ASIMOV_ENABLED", "true")
        }
    }

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(project(":shared:core"))
    implementation(project(":shared:design"))
    implementation(project(":shared:media"))
    implementation(project(":shared:roms"))
    implementation(project(":shared:input"))
    implementation(project(":shared:saves"))
    implementation(project(":shared:library"))
    implementation(project(":shared:words"))
    implementation(project(":shared:controls"))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.foundation)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.core.ktx)
    implementation(libs.documentfile)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":shared:core")))
    testImplementation(testFixtures(project(":shared:design")))
    testImplementation(testFixtures(project(":shared:media")))
    testImplementation(testFixtures(project(":shared:roms")))
    testImplementation(testFixtures(project(":shared:input")))
    testImplementation(testFixtures(project(":shared:saves")))
    testImplementation(testFixtures(project(":shared:library")))
    testImplementation(testFixtures(project(":shared:words")))
    testImplementation(testFixtures(project(":shared:controls")))
    testImplementation(libs.json)
    // On-device smoke tests (src/androidTest): test APK only, not in the app.
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core.ktx)
    androidTestImplementation(libs.androidx.test.ext.junit)
    // The help screenshot tour (tools/screenshots.bat) taps the app's buttons by their text.
    androidTestImplementation(libs.androidx.test.uiautomator)
}
