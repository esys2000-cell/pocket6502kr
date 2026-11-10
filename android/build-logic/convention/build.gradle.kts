plugins {
    `kotlin-dsl`
}

// compileOnly: the root build puts AGP and Kotlin on the classpath (its
// `apply false` plugins), so every module and these plugins share one copy.
dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("androidApp") {
            id = libs.plugins.pocket.android.app.get().pluginId
            implementationClass = "AndroidAppConventionPlugin"
        }
        register("androidLibrary") {
            id = libs.plugins.pocket.android.library.get().pluginId
            implementationClass = "AndroidLibraryConventionPlugin"
        }
        register("androidCompose") {
            id = libs.plugins.pocket.android.compose.get().pluginId
            implementationClass = "AndroidComposeConventionPlugin"
        }
        register("androidNative") {
            id = libs.plugins.pocket.android.native.get().pluginId
            implementationClass = "AndroidNativeConventionPlugin"
        }
        register("libretroPcHost") {
            id = libs.plugins.pocket.libretro.pc.host.get().pluginId
            implementationClass = "LibretroPcHostConventionPlugin"
        }
        register("libretroPcTests") {
            id = libs.plugins.pocket.libretro.pc.tests.get().pluginId
            implementationClass = "LibretroPcTestsConventionPlugin"
        }
    }
}
