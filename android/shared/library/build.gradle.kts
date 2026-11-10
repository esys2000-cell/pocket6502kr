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
    api(project(":shared:saves"))
    api(project(":shared:design"))
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel)
    testFixturesApi(testFixtures(project(":shared:saves")))
    testFixturesApi(testFixtures(project(":shared:design")))
    testImplementation(libs.junit)
}
