plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.rainbowdev.pocket.controls"
    testFixtures.enable = true
}

dependencies {
    api(project(":shared:core"))
    api(project(":shared:design"))
    api(project(":shared:input"))
    implementation(libs.compose.material.icons.core)
    implementation(libs.lifecycle.viewmodel)
    testImplementation(testFixtures(project(":shared:input")))
    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":shared:core")))
}
