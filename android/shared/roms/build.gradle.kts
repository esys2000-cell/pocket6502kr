plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.compose)
}

android {
    namespace = "com.rainbowdev.pocket.roms"
    testFixtures.enable = true
}

dependencies {
    api(project(":shared:design"))
    implementation(libs.documentfile)
    testFixturesApi(testFixtures(project(":shared:design")))
    testImplementation(libs.junit)
}
