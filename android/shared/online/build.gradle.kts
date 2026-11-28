plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.compose)
}

// The online libraries' browser and downloads (SHARED_MODULES_DESIGN.md 9.13).
// Its manifest adds INTERNET: only an app's online flavour depends on it,
// through a family's library module, so an offline build has no network code.
android {
    namespace = "com.rainbowdev.pocket.online"
}

dependencies {
    api(project(":shared:design"))
    api(project(":shared:library"))
    api(project(":shared:media"))
    implementation(project(":shared:core"))
    // BackHandler: B in a subfolder goes up one.
    implementation(libs.activity.compose)
    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":shared:core")))
    testImplementation(testFixtures(project(":shared:media")))
}
