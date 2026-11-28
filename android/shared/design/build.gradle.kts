plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.compose)
}

android {
    namespace = "com.rainbowdev.pocket.design"
    testFixtures.enable = true
}

dependencies {
    api(project(":shared:core"))
    // What every screen is built with: the modules above use it through design.
    api(libs.compose.ui)
    api(libs.compose.foundation)
    api(libs.compose.material3)
    // BackHandler: B while typing ends the typing (TypingBox), not the screen.
    implementation(libs.activity.compose)
    testFixturesImplementation(project(":shared:core"))
    testFixturesImplementation(testFixtures(project(":shared:core")))
    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":shared:core")))
}
