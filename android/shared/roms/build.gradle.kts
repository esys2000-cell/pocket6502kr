plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.compose)
}

android {
    namespace = "com.rainbowdev.pocket.roms"
    testFixtures.enable = true
}

dependencies {
    api(project(":shared:core"))
    implementation(project(":shared:design"))
    implementation(libs.documentfile)
    testFixturesImplementation(project(":shared:core"))
    testFixturesImplementation(testFixtures(project(":shared:core")))
    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":shared:core")))
}
