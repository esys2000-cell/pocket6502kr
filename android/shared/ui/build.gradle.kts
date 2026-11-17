plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.compose)
}

android {
    namespace = "com.rainbowdev.pocket.ui"
}

dependencies {
    api(project(":shared:controls"))
    api(project(":shared:core"))
    api(project(":shared:design"))
    api(project(":shared:family"))
    api(project(":shared:input"))
    api(project(":shared:library"))
    api(project(":shared:media"))
    api(project(":shared:roms"))
    api(project(":shared:saves"))
    api(project(":shared:words"))
    // Each app's activity extends PocketActivity, a ComponentActivity.
    api(libs.activity)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.androidx.core)
    implementation(libs.androidx.annotation)
    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":shared:core")))
    testImplementation(testFixtures(project(":shared:library")))
}
