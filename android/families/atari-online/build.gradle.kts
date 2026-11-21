plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.kotlin.serialization)
}

// Atarimania, the Atari family's online library (SHARED_MODULES_DESIGN.md 15.19):
// only an app's online flavour has it, and :shared:online's manifest adds
// INTERNET, so an offline build has no network code.
android {
    namespace = "com.rainbowdev.pocket.atari.online"
}

dependencies {
    api(project(":shared:online"))
    implementation(project(":families:atari"))
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.core)
}
