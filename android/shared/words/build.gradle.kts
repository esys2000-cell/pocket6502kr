plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.compose)
}

android {
    namespace = "com.rainbowdev.pocket.words"
    testFixtures.enable = true
}

dependencies {
    api(project(":shared:input"))
    testFixturesApi(testFixtures(project(":shared:input")))
    testImplementation(libs.junit)
}
