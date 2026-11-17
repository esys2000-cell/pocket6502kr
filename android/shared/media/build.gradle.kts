plugins {
    alias(libs.plugins.pocket.android.library)
}

android {
    namespace = "com.rainbowdev.pocket.media"
    testFixtures.enable = true
}

dependencies {
    api(project(":shared:core"))
    implementation(libs.documentfile)
    testFixturesApi(project(":shared:core"))
    testFixturesApi(testFixtures(project(":shared:core")))
    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":shared:core")))
}
