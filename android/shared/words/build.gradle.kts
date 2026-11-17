plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.compose)
}

android {
    namespace = "com.rainbowdev.pocket.words"
    testFixtures.enable = true
}

dependencies {
    api(project(":shared:core"))
    api(project(":shared:input"))
    implementation(project(":shared:design"))
    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":shared:core")))
}
