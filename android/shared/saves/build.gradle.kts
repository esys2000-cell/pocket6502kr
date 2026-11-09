plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.rainbowdev.pocket.saves"
    testFixtures.enable = true
}

dependencies {
    api(project(":shared:media"))
    api(project(":shared:roms"))
    testFixturesApi(testFixtures(project(":shared:media")))
    testFixturesApi(testFixtures(project(":shared:roms")))
    testImplementation(libs.junit)
}
