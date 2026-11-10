plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.rainbowdev.pocket.core"
    testFixtures.enable = true
}

dependencies {
    // Its contracts hand out flows and JSON: whoever uses core uses these.
    api(libs.kotlinx.coroutines.android)
    api(libs.kotlinx.serialization.json)
    implementation(libs.androidx.annotation)
    testImplementation(libs.junit)
}
