plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.compose)
}

android {
    namespace = "com.rainbowdev.pocket.input"
    testFixtures.enable = true
}

dependencies {
    api(project(":shared:core"))
    implementation(project(":shared:design"))
    testFixturesApi(testFixtures(project(":shared:core")))
    testFixturesImplementation(project(":shared:core"))
    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":shared:core")))
}
