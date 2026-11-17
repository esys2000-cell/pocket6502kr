plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.rainbowdev.pocket.library"
    testFixtures.enable = true
}

dependencies {
    api(project(":shared:core"))
    api(project(":shared:media"))
    api(project(":shared:saves"))
    implementation(project(":shared:design"))
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel)
    testFixturesApi(project(":shared:core"))
    testFixturesApi(project(":shared:media"))
    testFixturesApi(testFixtures(project(":shared:core")))
    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":shared:core")))
    testImplementation(testFixtures(project(":shared:media")))
}
