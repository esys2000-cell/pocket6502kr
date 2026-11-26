plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.kotlin.serialization)
}

// The Amiga's online library, WHDownload's and Amiga 500 Archive's games as one
// (notes AMIGA_ONLINE_DESIGN.md): only an app's online flavour has it, and
// :shared:online's manifest adds INTERNET, so an offline build has no network code.
android {
    namespace = "com.rainbowdev.pocket.amiga.online"
}

dependencies {
    api(project(":shared:online"))
    implementation(project(":families:amiga"))
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.core)
}
