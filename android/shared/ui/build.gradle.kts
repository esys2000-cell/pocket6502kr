plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.compose)
}

android {
    namespace = "com.rainbowdev.pocket.ui"
}

dependencies {
    api(project(":shared:family"))
    api(project(":shared:controls"))
    api(project(":shared:words"))
    api(project(":shared:library"))
    // Each app's activity extends PocketActivity, a ComponentActivity.
    api(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.core.ktx)
    implementation(libs.androidx.annotation)
    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":shared:library")))
}
