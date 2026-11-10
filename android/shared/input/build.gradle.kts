plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.compose)
}

android {
    namespace = "com.rainbowdev.pocket.input"
    testFixtures.enable = true
}

dependencies {
    api(project(":shared:design"))
    testFixturesApi(testFixtures(project(":shared:design")))
    testImplementation(libs.junit)
}
