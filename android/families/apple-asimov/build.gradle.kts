plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.compose)
}

// Asimov, the Apple family's online library: only an app's asimov flavour has
// it, and :shared:online's manifest adds INTERNET, so an offline build has no network code.
android {
    namespace = "com.pocket6502.asimov"

    defaultConfig {
        // Nothing here depends on how the ROMs are packaged.
        missingDimensionStrategy("romPackaging", "external")
    }
}

dependencies {
    api(project(":families:apple"))
    api(project(":shared:online"))
    testImplementation(libs.junit)
}
