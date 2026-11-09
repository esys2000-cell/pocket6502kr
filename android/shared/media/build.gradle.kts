plugins {
    alias(libs.plugins.pocket.android.library)
}

android {
    namespace = "com.rainbowdev.pocket.media"
    testFixtures.enable = true
}

dependencies {
    api(project(":shared:core"))
    api(libs.documentfile)
    testFixturesApi(testFixtures(project(":shared:core")))
    testImplementation(libs.junit)
}
