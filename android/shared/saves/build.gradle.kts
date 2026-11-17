plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.rainbowdev.pocket.saves"
    testFixtures.enable = true
}

dependencies {
    api(project(":shared:core"))
    api(project(":shared:media"))
    api(project(":shared:roms"))
    testFixturesApi(project(":shared:core"))
    testFixturesApi(testFixtures(project(":shared:media")))
    testFixturesImplementation(project(":shared:media"))
    testFixturesImplementation(testFixtures(project(":shared:core")))
    testImplementation(testFixtures(project(":shared:roms")))
    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":shared:core")))
    testImplementation(testFixtures(project(":shared:media")))
}
